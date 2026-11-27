package ru.sanatorium.dto;

import java.util.List;

/**
 * Набор показателей для страницы «Статистика».
 *
 * @param avgConfirmHours        среднее время ожидания подтверждения брони, часов (null - нет данных)
 * @param avgAppointmentLeadDays среднее время ожидания процедуры с момента записи, суток (null - нет данных)
 */
public record StatisticsView(
        long totalUsers,
        long guests,
        long staff,
        long admins,
        long rooms,
        long treatments,
        long bookingsTotal,
        long bookingsNew,
        long activeStays,
        long appointmentsTotal,
        long appointmentsScheduled,
        Double avgConfirmHours,
        Double avgAppointmentLeadDays,
        List<String> monthLabels,
        List<Long> monthCounts,
        List<String> topTreatmentNames,
        List<Long> topTreatmentCounts
) {
}
