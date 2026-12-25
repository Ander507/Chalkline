package dev.ander507.chalkline.model;

import java.util.UUID;

/** Anything stored in a workspace. Implementations are immutable, which is what makes undo a plain swap. */
public sealed interface Entity permits Profile, Group, Marker, Route, Sequence, Note, PracticeSession, Waypoint {
    UUID id();
}
