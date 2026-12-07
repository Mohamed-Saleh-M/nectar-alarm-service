package com.nectar.alarm.workorder;

/**
 * API view of a seeded maintenance technician.
 */
public record TechnicianResponse(
        Long id,
        String name,
        String specialty
) {
    public static TechnicianResponse from(Technician technician) {
        return new TechnicianResponse(
                technician.getId(),
                technician.getName(),
                technician.getSpecialty());
    }
}
