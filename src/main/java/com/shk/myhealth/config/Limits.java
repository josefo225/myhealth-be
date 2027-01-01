package com.shk.myhealth.config;

import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * The values the API accepts, all in one place. The numbers are texts when a validation
 * annotation uses them ({@code @DecimalMin}). The reasons are in CLAUDE.md.
 */
public final class Limits {

	/** The health limits are only for adults. */
	public static final int MIN_AGE = 18;
	/** Only catches typing mistakes in the birth date. */
	public static final int MAX_AGE = 120;

	public static final String MIN_HEIGHT_CM = "100";
	public static final String MAX_HEIGHT_CM = "250";

	public static final String MIN_KILOS = "30";
	public static final String MAX_KILOS = "300";

	/** The values of a machine: they only catch typing mistakes. */
	public static final String MIN_PART_KILOS = "0.1";
	public static final String MIN_FAT_PERCENT = "1";
	public static final String MAX_FAT_PERCENT = "75";
	public static final String MIN_VISCERAL_FAT_LEVEL = "1";
	public static final String MAX_VISCERAL_FAT_LEVEL = "60";
	public static final String MIN_RESTING_KCAL = "500";
	public static final String MAX_RESTING_KCAL = "6000";
	public static final String MIN_WAIST_HIP_RATIO = "0.5";
	public static final String MAX_WAIST_HIP_RATIO = "2";

	/** Skinfolds and tape measures: they only catch typing mistakes. */
	public static final String MIN_FOLD_MM = "1";
	public static final String MAX_FOLD_MM = "100";
	public static final String MIN_TAPE_CM = "10";
	public static final String MAX_TAPE_CM = "300";

	/** The ages of the people in Jackson and Pollock's studies: outside them, the result is less reliable. */
	public static final int MIN_STUDY_AGE = 18;
	public static final int MAX_STUDY_AGE_MALE = 61;
	public static final int MAX_STUDY_AGE_FEMALE = 55;

	/** Foods: they only catch typing mistakes. The labels round their numbers, so the sum can pass 100 g. */
	public static final int MAX_FOOD_NAME = 200;
	public static final String MIN_LABEL_AMOUNT = "1";
	public static final String MAX_LABEL_AMOUNT = "1000";
	public static final int MAX_KCAL_PER_100 = 1000;
	public static final int MAX_NUTRIENTS_PER_100_G = 110;
	/** 100 ml can weigh more than 100 g (honey, about 140 g). */
	public static final int MAX_NUTRIENTS_PER_100_ML = 160;
	public static final int MAX_PORTIONS = 30;
	public static final int MAX_PORTION_NAME = 100;
	public static final String MIN_PORTION_AMOUNT = "0.1";
	public static final String MAX_PORTION_AMOUNT = "5000";

	/** Recipes. An ingredient typed in grams or ml has the limits of a portion. */
	public static final int MAX_RECIPE_NAME = 200;
	public static final int MAX_SERVINGS = 100;
	public static final int MAX_INGREDIENTS = 50;
	public static final String MIN_PORTION_QUANTITY = "0.1";
	public static final String MAX_PORTION_QUANTITY = "100";

	/** The weekly plan: foods and recipes in a meal, and servings of a recipe. */
	public static final int MAX_MEAL_ITEMS = 30;
	public static final String MIN_PLAN_SERVINGS = "0.1";
	public static final String MAX_PLAN_SERVINGS = "100";
	/** In a day of the weekly plan. */
	public static final int MAX_PLAN_EXERCISES = 10;

	/** The daily record: what the user can add to a meal, and how many items can be answered at once. */
	public static final int MAX_ADDED_ITEMS = 30;
	public static final int MAX_ANSWERS = 300;
	/** In a day, besides the planned ones. */
	public static final int MAX_ADDED_EXERCISES = 10;
	/** The calories typed for one exercise, and the active ones of a watch in a day: they only catch typing mistakes. */
	public static final int MAX_EXERCISE_KCAL = 5000;
	public static final int MAX_ACTIVE_KCAL = 10000;

	/** The ages of the Compendium of Physical Activities: outside them the calories are less reliable. */
	public static final int MIN_COMPENDIUM_AGE = 19;
	public static final int MAX_COMPENDIUM_AGE = 59;
	/** Only catches typing mistakes. */
	public static final int MAX_EXERCISE_MINUTES = 600;

	/** The strength exercises that a user adds, hidden ones too. They are all sent together, so they need a limit. */
	public static final int MAX_OWN_STRENGTH_EXERCISES = 200;
	public static final int MAX_STRENGTH_EXERCISE_NAME = 100;
	/** A strength session and its sets: they only catch typing mistakes. */
	public static final int MAX_SESSION_EXERCISES = 30;
	public static final int MAX_SETS = 20;
	public static final String MAX_SET_KILOS = "500";
	public static final int MAX_REPETITIONS = 200;
	public static final int MAX_SET_SECONDS = 3600;

	/** Only catches typing mistakes (e.g. the year 0206). */
	public static final LocalDate OLDEST_DATE = LocalDate.of(1900, 1, 1);

	/**
	 * The time zones where each day starts first and ends last. The server doesn't know the
	 * user's zone, so a date is today when it is today in any of them.
	 */
	public static final ZoneOffset EARLIEST_ZONE = ZoneOffset.ofHours(14);
	public static final ZoneOffset LATEST_ZONE = ZoneOffset.ofHours(-12);

	/** Health limits: the lowest daily calorie target. */
	public static final int MIN_TARGET_KCAL_FEMALE = 1200;
	public static final int MIN_TARGET_KCAL_MALE = 1500;
	/** Only catches typing mistakes in the target. */
	public static final int MAX_TARGET_KCAL = 6000;

	/** How fast the weight can change. The highest one is a health limit. */
	public static final int MIN_GRAMS_PER_WEEK = 50;
	public static final int MAX_GRAMS_PER_WEEK = 900;
	public static final int DEFAULT_GRAMS_PER_WEEK = 250;

	private Limits() {
	}
}
