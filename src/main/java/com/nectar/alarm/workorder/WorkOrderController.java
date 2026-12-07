package com.nectar.alarm.workorder;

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
public class WorkOrderController {

    private final WorkOrderService workOrderService;
    private final PreventiveMaintenanceScheduler preventiveMaintenanceScheduler;

    public WorkOrderController(
            WorkOrderService workOrderService,
            PreventiveMaintenanceScheduler preventiveMaintenanceScheduler) {
        this.workOrderService = workOrderService;
        this.preventiveMaintenanceScheduler = preventiveMaintenanceScheduler;
    }

    @GetMapping("/work-orders")
    public List<WorkOrderSummaryResponse> listWorkOrders(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority) {
        return workOrderService.listWorkOrders(status, priority);
    }

    @GetMapping("/work-orders/{id}")
    public WorkOrderDetailResponse getWorkOrder(@PathVariable Long id) {
        return workOrderService.getWorkOrderDetail(id);
    }

    @PostMapping("/work-orders/{id}/assign")
    public WorkOrderDetailResponse assignWorkOrder(
            @PathVariable Long id,
            @Valid @RequestBody AssignWorkOrderRequest request) {
        return workOrderService.assign(id, request.technicianId());
    }

    @PostMapping("/work-orders/{id}/start")
    public WorkOrderDetailResponse startWorkOrder(@PathVariable Long id) {
        return workOrderService.start(id);
    }

    @PostMapping("/work-orders/{id}/close")
    public WorkOrderDetailResponse closeWorkOrder(
            @PathVariable Long id,
            @Valid @RequestBody CloseWorkOrderRequest request) {
        return workOrderService.close(id, request.notes());
    }

    @GetMapping("/technicians")
    public List<TechnicianResponse> listTechnicians() {
        return workOrderService.listTechnicians();
    }

    @PostMapping("/work-orders/preventive-maintenance/run")
    public List<WorkOrderSummaryResponse> runPreventiveMaintenance() {
        return preventiveMaintenanceScheduler.generateDueWorkOrders();
    }
}
