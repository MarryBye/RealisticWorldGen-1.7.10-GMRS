package com.marrybye.rwg.metrics;

/**
 * Categories used by the tick sampler. The sampler walks the stack of the running world tick and attributes every
 * sample to the first category it recognises, which makes the cost visible even for providers RWG does not own,
 * for example the Neorism Velmorra dimension.
 */
public enum TickBucket {

    CHUNK_GEN,
    LIGHT,
    ENTITY,
    SPAWN,
    IO,
    NEORISM,
    WORLD_TICK,
    OTHER;

    public static final TickBucket[] VALUES = values();
}
