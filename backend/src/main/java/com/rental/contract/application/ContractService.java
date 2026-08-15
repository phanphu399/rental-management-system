package com.rental.contract.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.building.domain.Building;
import com.rental.building.infrastructure.BuildingRepository;
import com.rental.common.access.AccessPolicy;
import com.rental.common.audit.AuditLogService;
import com.rental.common.error.BuildingNotFoundException;
import com.rental.common.error.ContractAlreadyExpiredException;
import com.rental.common.error.ContractAlreadyTerminatedException;
import com.rental.common.error.ContractDateInvalidException;
import com.rental.common.error.ContractNotFoundException;
import com.rental.common.error.ContractOverlapException;
import com.rental.common.error.DuplicateContractTenantException;
import com.rental.common.error.InvalidContractStatusException;
import com.rental.common.error.InvalidContractTenantException;
import com.rental.common.error.RoomNotAvailableException;
import com.rental.common.error.TenantContractOverlapException;
import com.rental.common.error.TenantNotFoundException;
import com.rental.contract.api.ContractResponse;
import com.rental.contract.api.ContractResponse.ContractTenantResponse;
import com.rental.contract.api.CreateContractRequest;
import com.rental.contract.api.TerminateContractRequest;
import com.rental.contract.api.UpdateContractRequest;
import com.rental.contract.domain.Contract;
import com.rental.contract.domain.ContractStatus;
import com.rental.contract.domain.ContractTenant;
import com.rental.contract.infrastructure.ContractRepository;
import com.rental.contract.infrastructure.ContractTenantRepository;
import com.rental.room.domain.Room;
import com.rental.room.infrastructure.RoomRepository;
import com.rental.security.usercontext.CurrentUser;
import com.rental.tenant.domain.Tenant;
import com.rental.tenant.infrastructure.TenantRepository;
import com.rental.user.domain.Role;

/**
 * Contract use cases (approved Phase 3 decisions). Landlords act on contracts
 * for rooms in buildings they own (authorization through the owning building);
 * tenants only read contracts where they are a linked party. Overlaps are
 * pre-checked in the same transaction and the DB EXCLUDE constraints are the
 * concurrency backstop. Status is derived from dates on read; the stored status
 * is reconciled on writes only.
 */
@Service
public class ContractService {

    private final ContractRepository contractRepository;
    private final ContractTenantRepository contractTenantRepository;
    private final RoomRepository roomRepository;
    private final BuildingRepository buildingRepository;
    private final TenantRepository tenantRepository;
    private final AccessPolicy accessPolicy;
    private final AuditLogService auditLogService;

    public ContractService(ContractRepository contractRepository,
            ContractTenantRepository contractTenantRepository, RoomRepository roomRepository,
            BuildingRepository buildingRepository, TenantRepository tenantRepository,
            AccessPolicy accessPolicy, AuditLogService auditLogService) {
        this.contractRepository = contractRepository;
        this.contractTenantRepository = contractTenantRepository;
        this.roomRepository = roomRepository;
        this.buildingRepository = buildingRepository;
        this.tenantRepository = tenantRepository;
        this.accessPolicy = accessPolicy;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public ContractResponse create(CurrentUser caller, CreateContractRequest request) {
        LocalDate startDate = request.startDate();
        LocalDate endDate = request.endDate();
        if (endDate.isBefore(startDate)) {
            throw new ContractDateInvalidException();
        }
        Room room = requireRoomForManagement(caller, request.roomId());
        List<CreateContractRequest.TenantEntry> entries = validateTenantEntries(request.tenants());

        LocalDate endExclusive = endDate.plusDays(1);
        if (contractRepository.existsRoomOverlap(room.getId(), startDate, endExclusive, 0L)) {
            throw new RoomNotAvailableException();
        }
        for (CreateContractRequest.TenantEntry entry : entries) {
            Tenant tenant = tenantRepository.findByIdAndCreatedBy(entry.tenantId(), caller.id())
                    .orElseThrow(TenantNotFoundException::new);
            if (contractRepository.existsTenantOverlap(tenant.getId(), startDate, endExclusive, 0L)) {
                throw new TenantContractOverlapException();
            }
        }

        Contract contract = contractRepository.saveAndFlush(new Contract(room.getId(), startDate, endDate,
                money(request.rentAmount()), money(request.agreedDeposit()), request.paymentDay(), caller.id()));
        for (CreateContractRequest.TenantEntry entry : entries) {
            contractTenantRepository.insertTenant(contract.getId(), entry.tenantId(),
                    Boolean.TRUE.equals(entry.lead()), startDate, endExclusive);
        }
        ContractResponse response = toResponse(contract);
        auditLogService.record(caller.id(), "CONTRACT_CREATE", "contract", contract.getId(), null, response);
        return response;
    }

    @Transactional(readOnly = true)
    public Page<ContractResponse> list(CurrentUser caller, ContractListQuery query, Pageable pageable) {
        LocalDate today = LocalDate.now();
        String status = query.status() == null ? null : query.status().name();
        if (caller.role() == Role.TENANT) {
            return contractRepository.listForTenant(caller.id(), query.from(), query.to(), status, today,
                    pageable).map(this::toResponse);
        }
        if (query.buildingId() != null) {
            requireBuildingForManagement(caller, query.buildingId());
        }
        if (query.roomId() != null) {
            requireRoomForManagement(caller, query.roomId());
        }
        if (query.tenantId() != null) {
            tenantRepository.findByIdAndCreatedBy(query.tenantId(), caller.id())
                    .orElseThrow(TenantNotFoundException::new);
        }
        return contractRepository.listByOwner(caller.id(), query.buildingId(), query.roomId(), query.tenantId(),
                query.from(), query.to(), status, today, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public ContractResponse get(CurrentUser caller, long id) {
        Contract contract = contractRepository.findById(id).orElseThrow(ContractNotFoundException::new);
        if (caller.role() == Role.TENANT) {
            boolean isParty = contractTenantRepository.existsByContractIdAndTenantUserId(id, caller.id());
            accessPolicy.assertContractVisibleForTenant(caller.id(), isParty);
        } else {
            requireRoomForManagement(caller, contract.getRoomId());
        }
        return toResponse(contract);
    }

    @Transactional
    public ContractResponse update(CurrentUser caller, long id, UpdateContractRequest request) {
        Contract contract = requireManageableContract(caller, id);
        if (contract.effectiveStatus(LocalDate.now()) != ContractStatus.ACTIVE) {
            throw new InvalidContractStatusException();
        }
        LocalDate newEndDate = request.endDate();
        if (newEndDate.isBefore(LocalDate.now())) {
            throw new ContractDateInvalidException();
        }
        if (newEndDate.isBefore(contract.getStartDate())) {
            throw new ContractDateInvalidException();
        }

        LocalDate endExclusive = newEndDate.plusDays(1);
        if (contractRepository.existsRoomOverlap(contract.getRoomId(), contract.getStartDate(), endExclusive,
                contract.getId())) {
            throw new ContractOverlapException();
        }
        List<ContractTenant> tenants = contractTenantRepository.findByContractId(contract.getId());
        for (ContractTenant ct : tenants) {
            if (contractRepository.existsTenantOverlap(ct.getTenantId(), contract.getStartDate(), endExclusive,
                    contract.getId())) {
                throw new TenantContractOverlapException();
            }
        }

        ContractResponse before = toResponse(contract);
        contract.update(money(request.rentAmount()), money(request.agreedDeposit()), request.paymentDay(), newEndDate);

        contractRepository.save(contract);
        contractTenantRepository.syncOccupiedRange(contract.getId());
        ContractResponse after = toResponse(contract);
        auditLogService.record(caller.id(), "CONTRACT_UPDATE", "contract", contract.getId(), before, after);
        return after;
    }

    @Transactional
    public ContractResponse terminate(CurrentUser caller, long id, TerminateContractRequest request) {
        Contract contract = requireManageableContract(caller, id);
        if (contract.isTerminated()) {
            throw new ContractAlreadyTerminatedException();
        }
        if (contract.effectiveStatus(LocalDate.now()) == ContractStatus.EXPIRED) {
            throw new ContractAlreadyExpiredException();
        }
        LocalDate terminationDate = request.terminationDate();
        if (terminationDate.isBefore(contract.getStartDate()) || terminationDate.isAfter(contract.getEndDate())) {
            throw new ContractDateInvalidException();
        }

        ContractResponse before = toResponse(contract);
        contract.terminate(terminationDate, request.reason().trim());
        contractRepository.save(contract);
        contractTenantRepository.syncOccupiedRange(contract.getId());
        ContractResponse after = toResponse(contract);
        auditLogService.record(caller.id(), "CONTRACT_TERMINATE", "contract", contract.getId(), before, after);
        return after;
    }

    private List<CreateContractRequest.TenantEntry> validateTenantEntries(
            List<CreateContractRequest.TenantEntry> entries) {
        if (entries.isEmpty()) {
            throw new InvalidContractTenantException();
        }
        Set<Long> tenantIds = new HashSet<>();
        long leadCount = 0;
        for (CreateContractRequest.TenantEntry entry : entries) {
            if (!tenantIds.add(entry.tenantId())) {
                throw new DuplicateContractTenantException();
            }
            if (Boolean.TRUE.equals(entry.lead())) {
                leadCount++;
            }
        }
        if (leadCount != 1) {
            throw new InvalidContractTenantException();
        }
        return entries;
    }

    private Contract requireManageableContract(CurrentUser caller, long id) {
        Contract contract = contractRepository.findById(id).orElseThrow(ContractNotFoundException::new);
        requireRoomForManagement(caller, contract.getRoomId());
        return contract;
    }

    private Room requireRoomForManagement(CurrentUser caller, long roomId) {
        Room room = roomRepository.findByIdAndDeletedAtIsNull(roomId).orElseThrow(com.rental.common.error.RoomNotFoundException::new);
        requireBuildingForManagement(caller, room.getBuildingId());
        return room;
    }

    private Building requireBuildingForManagement(CurrentUser caller, long buildingId) {
        Building building = buildingRepository.findByIdAndDeletedAtIsNull(buildingId)
                .orElseThrow(BuildingNotFoundException::new);
        accessPolicy.assertContractManage(caller.id(), building.getOwnerId());
        return building;
    }

    private BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    private ContractResponse toResponse(Contract contract) {
        List<ContractTenantResponse> tenants = contractTenantRepository.findByContractId(contract.getId()).stream()
                .map(ct -> new ContractTenantResponse(ct.getTenantId(), ct.isLead()))
                .toList();
        return new ContractResponse(contract.getId(), contract.getRoomId(), contract.getStartDate(),
                contract.getEndDate(), contract.getRentAmount().stripTrailingZeros().toPlainString(),
                contract.getAgreedDeposit().stripTrailingZeros().toPlainString(), contract.getPaymentDay(),
                contract.effectiveStatus(LocalDate.now()), contract.getTerminatedDate(),
                contract.getTerminationReason(), tenants, contract.getCreatedAt(), contract.getUpdatedAt());
    }
}
