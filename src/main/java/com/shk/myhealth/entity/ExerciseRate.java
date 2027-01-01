package com.shk.myhealth.entity;

import java.math.BigDecimal;

import jakarta.persistence.Embeddable;

/** What the calories of an exercise depend on, besides its minutes: its MET and the user's weight. */
@Embeddable
public record ExerciseRate(BigDecimal met, BigDecimal kilos) {
}
