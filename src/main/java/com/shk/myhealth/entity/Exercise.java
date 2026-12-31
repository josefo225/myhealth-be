package com.shk.myhealth.entity;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * The exercises and their levels, in the order to show them. The MET and the code of each level are the ones of the
 * 2024 Adult Compendium of Physical Activities ({@link #SOURCE_URL}), which asks not to change its values.
 */
public enum Exercise {
	WALKING(level("SLOW", "2.8", "17152"), level("NORMAL", "3.8", "17190"), level("FAST", "4.8", "17200"),
			level("VERY_FAST", "5.5", "17220"), level("UPHILL", "5.3", "17034")),
	HIKING(level("GENERAL", "5.3", "17082")),
	RUNNING(level("JOGGING", "7.5", "12020"), level("KMH_8", "8.5", "12030"), level("KMH_9", "9.0", "12045"),
			level("KMH_10", "9.3", "12050"), level("KMH_11", "11.0", "12070"),
			level("KMH_12", "11.8", "12080"), level("KMH_13", "12.0", "12090")),
	CYCLING(level("EASY", "4.0", "01010"), level("LIGHT", "6.8", "01020"), level("MODERATE", "8.0", "01030"),
			level("FAST", "10.0", "01040"), level("MOUNTAIN", "8.5", "01009")),
	STATIONARY_BIKE(level("LIGHT", "4.0", "01214"), level("MODERATE", "5.0", "01216"),
			level("HARD", "10.8", "01236"), level("SPINNING_CLASS", "9.0", "01270")),
	ELLIPTICAL(level("MODERATE", "5.0", "02048"), level("HARD", "9.0", "02049")),
	ROWING_MACHINE(level("MODERATE", "5.0", "02071"), level("HARD", "7.5", "02072")),
	STAIR_MACHINE(level("GENERAL", "9.3", "02065")),
	STRENGTH_TRAINING(level("NORMAL", "3.5", "02054"), level("HARD", "6.0", "02050")),
	BODYWEIGHT_EXERCISES(level("LIGHT", "2.8", "02024"), level("MODERATE", "3.8", "02022"),
			level("HARD", "7.5", "02020")),
	CIRCUIT_TRAINING(level("LIGHT", "3.5", "02034"), level("MODERATE", "5.0", "02035")),
	HIIT(level("MODERATE", "7.0", "02210"), level("HARD", "11.0", "02214")),
	JUMP_ROPE(level("GENERAL", "11.0", "02068")),
	AEROBICS(level("LOW_IMPACT", "4.8", "02005"), level("HIGH_IMPACT", "8.0", "02006")),
	ZUMBA(level("GENERAL", "6.5", "02310")),
	PILATES(level("GENERAL", "2.8", "02105")),
	YOGA(level("HATHA", "2.3", "02150"), level("POWER", "4.0", "02160")),
	STRETCHING(level("GENERAL", "2.3", "02101")),
	SWIMMING(level("SLOW", "5.8", "18240"), level("FAST", "9.8", "18230")),
	SOCCER(level("CASUAL", "7.0", "15610"), level("COMPETITIVE", "9.5", "15605")),
	BASKETBALL(level("CASUAL", "6.0", "15050"), level("GAME", "8.0", "15040")),
	TENNIS(level("DOUBLES", "6.0", "15680"), level("SINGLES", "8.0", "15690")),
	BOXING(level("PUNCHING_BAG", "5.8", "15110"), level("SPARRING", "7.8", "15120"));

	public static final String SOURCE_NAME = "2024 Adult Compendium of Physical Activities";
	public static final String SOURCE_URL = "https://pacompendium.com/adult-compendium/";

	private final List<Level> levels;

	Exercise(Level... levels) {
		this.levels = List.of(levels);
	}

	/**
	 * @param name {@code GENERAL} when the exercise has only one
	 * @param met  the energy it uses: 1 = resting
	 * @param code its number in the Compendium
	 */
	public record Level(String name, BigDecimal met, String code) {
	}

	public List<Level> getLevels() {
		return levels;
	}

	public Optional<Level> findLevel(String name) {
		return levels.stream().filter(level -> level.name().equals(name)).findFirst();
	}

	private static Level level(String name, String met, String code) {
		return new Level(name, new BigDecimal(met), code);
	}
}
