package com.rental.payment.application;

import org.springframework.stereotype.Component;
import com.rental.building.domain.Building;
import com.rental.building.infrastructure.BuildingRepository;
import com.rental.common.access.AccessPolicy;
import com.rental.common.error.BuildingNotFoundException;
import com.rental.common.error.ContractNotFoundException;
import com.rental.common.error.PaymentNotFoundException;
import com.rental.common.error.RoomNotFoundException;
import com.rental.contract.domain.Contract;
import com.rental.contract.infrastructure.ContractRepository;
import com.rental.contract.infrastructure.ContractTenantRepository;
import com.rental.payment.domain.Payment;
import com.rental.payment.infrastructure.PaymentRepository;
import com.rental.room.domain.Room;
import com.rental.room.infrastructure.RoomRepository;
import com.rental.security.usercontext.CurrentUser;
import com.rental.user.domain.Role;

/**
 * Central payment authorization (approved Phase 6 decisions). Landlords record
 * and reverse payments for contracts of buildings they own (payment ->
 * contract -> room -> building -> owner). Tenants are strictly read-only and
 * scoped to contracts where they are a linked party; they can never create or
 * reverse a payment. IDs always come from validated paths/loads.
 */
@Component
public class PaymentAccess {

    private final PaymentRepository paymentRepository;
    private final ContractRepository contractRepository;
    private final ContractTenantRepository contractTenantRepository;
    private final RoomRepository roomRepository;
    private final BuildingRepository buildingRepository;
    private final AccessPolicy accessPolicy;

    public PaymentAccess(PaymentRepository paymentRepository, ContractRepository contractRepository,
            ContractTenantRepository contractTenantRepository, RoomRepository roomRepository,
            BuildingRepository buildingRepository, AccessPolicy accessPolicy) {
        this.paymentRepository = paymentRepository;
        this.contractRepository = contractRepository;
        this.contractTenantRepository = contractTenantRepository;
        this.roomRepository = roomRepository;
        this.buildingRepository = buildingRepository;
        this.accessPolicy = accessPolicy;
    }

    public Contract requireContractManagedByLandlord(CurrentUser caller, long contractId) {
        Contract contract = requireContract(contractId);
        requireBuildingManagedByLandlord(caller, contract.getRoomId());
        return contract;
    }

    /** Role-aware visibility for a contract (landlord ownership or tenant party). */
    public Contract requireContractVisible(CurrentUser caller, long contractId) {
        Contract contract = requireContract(contractId);
        if (caller.role() == Role.TENANT) {
            boolean isParty = contractTenantRepository.existsByContractIdAndTenantUserId(contractId, caller.id());
            accessPolicy.assertContractVisibleForTenant(caller.id(), isParty);
        } else {
            requireBuildingManagedByLandlord(caller, contract.getRoomId());
        }
        return contract;
    }

    public Payment requirePaymentManagedByLandlord(CurrentUser caller, long paymentId) {
        Payment payment = requirePayment(paymentId);
        requireContractManagedByLandlord(caller, payment.getContractId());
        return payment;
    }

    /** Role-aware visibility for a single payment (landlord ownership or tenant party). */
    public Payment requirePaymentVisible(CurrentUser caller, long paymentId) {
        Payment payment = requirePayment(paymentId);
        if (caller.role() == Role.TENANT) {
            boolean isParty = contractTenantRepository.existsByContractIdAndTenantUserId(
                    payment.getContractId(), caller.id());
            accessPolicy.assertPaymentVisibleForTenant(caller.id(), isParty);
        } else {
            requireContractManagedByLandlord(caller, payment.getContractId());
        }
        return payment;
    }

    private Building requireBuildingManagedByLandlord(CurrentUser caller, long roomId) {
        Room room = roomRepository.findByIdAndDeletedAtIsNull(roomId).orElseThrow(RoomNotFoundException::new);
        Building building = buildingRepository.findByIdAndDeletedAtIsNull(room.getBuildingId())
                .orElseThrow(BuildingNotFoundException::new);
        accessPolicy.assertPaymentManage(caller.id(), building.getOwnerId());
        return building;
    }

    private Contract requireContract(long contractId) {
        return contractRepository.findById(contractId).orElseThrow(ContractNotFoundException::new);
    }

    private Payment requirePayment(long paymentId) {
        return paymentRepository.findById(paymentId).orElseThrow(PaymentNotFoundException::new);
    }
}