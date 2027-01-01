package com.shk.myhealth.dto.response;

import java.util.List;

/** @param days the seven, from Monday to Sunday */
public record BalanceWeekDetailResponse(BalanceWeekResponse week, List<BalanceDayResponse> days) {
}
