package com.shk.myhealth.entity;

/** How much a user moves in daily life, <strong>without exercise</strong> (recorded apart). */
public enum ActivityLevel {
	/** Desk work, little walking. */
	MOSTLY_SITTING,
	/** Desk work, housework and some walking. */
	LIGHT_MOVEMENT,
	/** For example a waiter or a shop assistant. */
	ON_YOUR_FEET,
	/** For example farm work or construction. */
	PHYSICAL_WORK
}
