package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * The averages per day of a week. The ones that have no days are {@code null}.
 *
 * @param inProgress     it is the current week
 * @param countedDays    the days that {@code eaten} uses
 * @param burnedDays     the days that {@code burnedKcal} and {@code differenceKcal} use: the ones that count and have
 *                       a weight
 * @param differenceKcal eaten - burned, both of the same days
 * @param targetKcal     of the days that count, or of the seven when none does; {@code null} without a goal
 * @param targetChanged  the target wasn't the same all the week
 * @param kilos          of the weights recorded that week
 * @param weights        how many they are
 */
public record BalanceWeekResponse(LocalDate monday, LocalDate sunday, boolean inProgress, int countedDays,
		int burnedDays, BalanceDayResponse.Eaten eaten, Integer burnedKcal, Integer differenceKcal, Integer targetKcal,
		boolean targetChanged, BigDecimal kilos, int weights) {
}
