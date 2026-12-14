package com.marrybye.rwg.metrics;

/** Timed phases of chunk generation, measured directly inside the RWG generator. */
public enum GenPhase {

    NOISE,
    TERRAIN,
    SURFACE,
    CAVES,
    STRUCTURES,
    SKYLIGHT,
    POPULATE,
    TOTAL;

    public static final GenPhase[] VALUES = values();
}
