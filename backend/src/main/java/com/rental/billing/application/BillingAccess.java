package com.rental.billing.application;

import org.springframework.stereotype.Component;
import com.rental.billing.domain.Invoice;
import com.rental.billing.infrastructure.InvoiceRepository;
import com.rental.building.domain.Building;
import com.rental.building.infrastructure.BuildingRepository;
import com.rental.common.access.AccessPolicy;
import com.rental.common.error.BuildingNotFoundException;
import com.rental.common.error.ContractNotFoundException;
import com.rental.common.error.InvoiceNotFoundException;
import com.rental.common.error.RoomNotFoundException;
import com.rental.contract.domain.Contract;
import com.rental.contract.infrastructure.ContractRepository;
import com.rental.contract.infrastructure.ContractTenantRepository;
import com.rental.room.domain.Room;
import com.rental.room.infrastructure.RoomRepository;
import com.rental.security.usercontext.CurrentUser;
import com.rental.user.domain.Role;

/**
 * Central billing authorization (approved Phase 5 decisions). Landlords act on
 * invoices and rates of buildings they own (invoice -> contract -> room ->
 * building -> owner). Tenants are strictly read-only for invoices belonging to
 * contracts where they are a linked party. IDs always come from validated
 * paths/loads, never from the client.
 */
@Component
public class BillingAccess {

    private final InvoiceRepository invoiceRepository;
    private final ContractRepository contractRepository;
    private final ContractTenantRepository contractTenantRepository;
    private final RoomRepository roomRepository;
    private final BuildingRepository buildingRepository;
    private final AccessPolicy accessPolicy;

    public BillingAccess(InvoiceRepository invoiceRepository, ContractRepository contractRepository,
            ContractTenantRepository contractTenantRepository, RoomRepository roomRepository,
            BuildingRepository buildingRepository, AccessPolicy accessPolicy) {
        this.invoiceRepository = invoiceRepository;
        this.contractRepository = contractRepository;
        this.contractTenantRepository = contractTenantRepository;
        this.roomRepository = roomRepository;
        this.buildingRepository = buildingRepository;
        this.accessPolicy = accessPolicy;
    }

    public Building requireBuildingManagedByLandlord(CurrentUser caller, long buildingId) {
        Building building = buildingRepository.findByIdAndDeletedAtIsNull(buildingId)
                .orElseThrow(BuildingNotFoundException::new);
        accessPolicy.assertInvoiceManage(caller.id(), building.getOwnerId());
        return building;
    }

    public Contract requireContractManagedByLandlord(CurrentUser caller, long contractId) {
        Contract contract = requireContract(contractId);
        requireRoomManagedByLandlord(caller, contract.getRoomId());
        return contract;
    }

    public Room requireRoomManagedByLandlord(CurrentUser caller, long roomId) {
        Room room = roomRepository.findByIdAndDeletedAtIsNull(roomId).orElseThrow(RoomNotFoundException::new);
        requireBuildingManagedByLandlord(caller, room.getBuildingId());
        return room;
    }

    public Invoice requireInvoiceManagedByLandlord(CurrentUser caller, long invoiceId) {
        Invoice invoice = requireInvoice(invoiceId);
        requireContractManagedByLandlord(caller, invoice.getContractId());
        return invoice;
    }

    /** Role-aware visibility for a single invoice (landlord ownership or tenant party). */
    public Invoice requireInvoiceVisible(CurrentUser caller, long invoiceId) {
        Invoice invoice = requireInvoice(invoiceId);
        if (caller.role() == Role.TENANT) {
            boolean isParty = contractTenantRepository.existsByContractIdAndTenantUserId(
                    invoice.getContractId(), caller.id());
            accessPolicy.assertContractVisibleForTenant(caller.id(), isParty);
        } else {
            requireContractManagedByLandlord(caller, invoice.getContractId());
        }
        return invoice;
    }

    /** Role-aware visibility for a contract (landlord ownership or tenant party). */
    public Contract requireContractVisible(CurrentUser caller, long contractId) {
        Contract contract = requireContract(contractId);
        if (caller.role() == Role.TENANT) {
            boolean isParty = contractTenantRepository.existsByContractIdAndTenantUserId(contractId, caller.id());
            accessPolicy.assertContractVisibleForTenant(caller.id(), isParty);
        } else {
            requireContractManagedByLandlord(caller, contractId);
        }
        return contract;
    }
    private Contract requireContract(long contractId) {
        return contractRepository.findById(contractId).orElseThrow(ContractNotFoundException::new);
    }

    private Invoice requireInvoice(long invoiceId) {
        return invoiceRepository.findById(invoiceId).orElseThrow(InvoiceNotFoundException::new);
    }
}
