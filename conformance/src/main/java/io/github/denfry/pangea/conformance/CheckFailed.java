package io.github.denfry.pangea.conformance;

/** A conformance check did not observe what it expected. */
final class CheckFailed extends Exception {

    CheckFailed(String message) {
        super(message);
    }
}
