package ru.sanatorium.dto;

import java.util.List;

/**
 * Набор показателей для страницы «Статистика».
 *
 * @param totalUsers             всего пользователей
 * @param guests                 из них отдыхающих
 * @param staff                  из них сотрудников
 * @param admins                 из них администраторов
 * @param rooms                  номеров в номерном фонде
 * @param treatments             процедур в каталоге
 * @param bookingsTotal          всего броней
 * @param bookingsNew            броней, ждущих подтверждения
 * @param activeStays            гостей, проживающих сегодня
 * @param appointmentsTotal      всего записей на процедуры
 * @param appointmentsScheduled  предстоящих записей (не отменены, время ещё не наступило)
 * @param avgConfirmHours        среднее время ожидания подтверждения брони, часов (null - нет данных)
 * @param avgAppointmentLeadDays среднее время ожидания процедуры с момента записи, суток (null - нет данных)
 * @param monthLabels            подписи месяцев для графика «Брони по месяцам»
 * @param monthCounts            число броней по этим месяцам
 * @param topTreatmentNames      названия самых популярных процедур
 * @param topTreatmentCounts     число записей на эти процедуры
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
