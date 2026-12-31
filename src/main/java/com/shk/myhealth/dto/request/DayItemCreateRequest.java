package com.shk.myhealth.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Body of {@code POST /api/v1/days/{date}/items}: something that wasn't planned, written like in the plan. */
public record DayItemCreateRequest(@NotNull Long mealId, @NotNull @Valid PlanItemRequest item) {
}
