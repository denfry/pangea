package io.github.denfry.pangea.api;

/** Where a runtime runs. A plugin has one entrypoint per environment it supports. */
public enum Environment {
    /** A game server (Paper, Folia, Fabric, NeoForge): worlds, entities, blocks. */
    SERVER,
    /** A proxy (Velocity): connections and backend servers, no game world. */
    PROXY
}
