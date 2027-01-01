package com.shk.myhealth.entity;

/**
 * The fixed exercises of the strength sessions, the same for every user, in the order to show them. They aren't the
 * activities of {@link Exercise}, which only have minutes and calories.
 */
public enum StrengthExercise {
	BENCH_PRESS(MuscleGroup.CHEST),
	INCLINE_BENCH_PRESS(MuscleGroup.CHEST),
	DUMBBELL_BENCH_PRESS(MuscleGroup.CHEST),
	INCLINE_DUMBBELL_PRESS(MuscleGroup.CHEST),
	CHEST_PRESS_MACHINE(MuscleGroup.CHEST),
	CABLE_FLY(MuscleGroup.CHEST),
	PUSH_UP(MuscleGroup.CHEST, StrengthType.BODY_WEIGHT),
	DIP(MuscleGroup.CHEST, StrengthType.BODY_WEIGHT),
	DEADLIFT(MuscleGroup.BACK),
	BARBELL_ROW(MuscleGroup.BACK),
	DUMBBELL_ROW(MuscleGroup.BACK),
	SEATED_CABLE_ROW(MuscleGroup.BACK),
	LAT_PULLDOWN(MuscleGroup.BACK),
	T_BAR_ROW(MuscleGroup.BACK),
	PULL_UP(MuscleGroup.BACK, StrengthType.BODY_WEIGHT),
	CHIN_UP(MuscleGroup.BACK, StrengthType.BODY_WEIGHT),
	BACK_EXTENSION(MuscleGroup.BACK, StrengthType.BODY_WEIGHT),
	SQUAT(MuscleGroup.LEGS),
	FRONT_SQUAT(MuscleGroup.LEGS),
	LEG_PRESS(MuscleGroup.LEGS),
	HACK_SQUAT(MuscleGroup.LEGS),
	ROMANIAN_DEADLIFT(MuscleGroup.LEGS),
	LUNGE(MuscleGroup.LEGS),
	BULGARIAN_SPLIT_SQUAT(MuscleGroup.LEGS),
	LEG_EXTENSION(MuscleGroup.LEGS),
	LEG_CURL(MuscleGroup.LEGS),
	HIP_THRUST(MuscleGroup.LEGS),
	STANDING_CALF_RAISE(MuscleGroup.LEGS),
	SEATED_CALF_RAISE(MuscleGroup.LEGS),
	HIP_ABDUCTION_MACHINE(MuscleGroup.LEGS),
	OVERHEAD_PRESS(MuscleGroup.SHOULDERS),
	DUMBBELL_SHOULDER_PRESS(MuscleGroup.SHOULDERS),
	SHOULDER_PRESS_MACHINE(MuscleGroup.SHOULDERS),
	LATERAL_RAISE(MuscleGroup.SHOULDERS),
	FRONT_RAISE(MuscleGroup.SHOULDERS),
	REAR_DELT_FLY(MuscleGroup.SHOULDERS),
	FACE_PULL(MuscleGroup.SHOULDERS),
	BARBELL_CURL(MuscleGroup.ARMS),
	DUMBBELL_CURL(MuscleGroup.ARMS),
	HAMMER_CURL(MuscleGroup.ARMS),
	PREACHER_CURL(MuscleGroup.ARMS),
	TRICEPS_PUSHDOWN(MuscleGroup.ARMS),
	OVERHEAD_TRICEPS_EXTENSION(MuscleGroup.ARMS),
	SKULL_CRUSHER(MuscleGroup.ARMS),
	CLOSE_GRIP_BENCH_PRESS(MuscleGroup.ARMS),
	CABLE_CRUNCH(MuscleGroup.CORE),
	CRUNCH(MuscleGroup.CORE, StrengthType.BODY_WEIGHT),
	HANGING_LEG_RAISE(MuscleGroup.CORE, StrengthType.BODY_WEIGHT),
	PLANK(MuscleGroup.CORE, StrengthType.TIME),
	SIDE_PLANK(MuscleGroup.CORE, StrengthType.TIME);

	private final MuscleGroup muscleGroup;
	private final StrengthType type;

	StrengthExercise(MuscleGroup muscleGroup) {
		this(muscleGroup, StrengthType.WEIGHT);
	}

	StrengthExercise(MuscleGroup muscleGroup, StrengthType type) {
		this.muscleGroup = muscleGroup;
		this.type = type;
	}

	public MuscleGroup getMuscleGroup() {
		return muscleGroup;
	}

	public StrengthType getType() {
		return type;
	}
}
