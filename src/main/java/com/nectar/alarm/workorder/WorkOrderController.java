package com.nectar.alarm.workorder;

import com.nectar.alarm.common.PagedResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST endpoints for the CMMS work order workflow and technician directory.
 */
@RestController
@Tag(name = "Work Orders (CMMS)", description = "Maintenance work order lifecycle, technicians, and preventive maintenance")
public class WorkOrderController {

    private final WorkOrderService workOrderService;
    private final PreventiveMaintenanceScheduler preventiveMaintenanceScheduler;

    public WorkOrderController(
            WorkOrderService workOrderService,
            PreventiveMaintenanceScheduler preventiveMaintenanceScheduler) {
        this.workOrderService = workOrderService;
        this.preventiveMaintenanceScheduler = preventiveMaintenanceScheduler;
    }

    @Operation(summary = "List work orders (paginated, max 10 per page) with optional status, priority, building, and sort filters")
    @GetMapping("/work-orders")
    public PagedResponse<WorkOrderSummaryResponse> listWorkOrders(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String building,
            @RequestParam(defaultValue = "false") boolean excludeClosed,
            @RequestParam(defaultValue = "createdAt") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return workOrderService.listWorkOrders(status, priority, building, excludeClosed, sort, page, size);
    }

    @Operation(summary = "Get a single work order with its full chronological history")
    @GetMapping("/work-orders/{id}")
    public WorkOrderDetailResponse getWorkOrder(@PathVariable Long id) {
        return workOrderService.getWorkOrderDetail(id);
    }

    @Operation(summary = "Assign an OPEN work order to a technician (OPEN -> ASSIGNED)")
    @PostMapping("/work-orders/{id}/assign")
    public WorkOrderDetailResponse assignWorkOrder(
            @PathVariable Long id,
            @Valid @RequestBody AssignWorkOrderRequest request) {
        return workOrderService.assign(id, request.technicianId());
    }

    @Operation(summary = "Start an ASSIGNED work order (ASSIGNED -> IN_PROGRESS)")
    @PostMapping("/work-orders/{id}/start")
    public WorkOrderDetailResponse startWorkOrder(@PathVariable Long id) {
        return workOrderService.start(id);
    }

    @Operation(summary = "Close an IN_PROGRESS work order with technician notes (IN_PROGRESS -> CLOSED)")
    @PostMapping("/work-orders/{id}/close")
    public WorkOrderDetailResponse closeWorkOrder(
            @PathVariable Long id,
            @Valid @RequestBody CloseWorkOrderRequest request) {
        return workOrderService.close(id, request.notes());
    }

    @Operation(summary = "List seeded maintenance technicians")
    @GetMapping("/technicians")
    public List<TechnicianResponse> listTechnicians() {
        return workOrderService.listTechnicians();
    }

    @Operation(summary = "Trigger the 90-day preventive maintenance check for FCU assets on demand")
    @PostMapping("/work-orders/preventive-maintenance/run")
    public List<WorkOrderSummaryResponse> runPreventiveMaintenance() {
        return preventiveMaintenanceScheduler.generateDueWorkOrders();
    }
}
