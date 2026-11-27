package io.github.denfry.pangea.api.command;

/**
 * A command argument type. Every type maps to an argument type vanilla clients understand, so a
 * Pangea command never sends a client something it cannot parse.
 */
public sealed interface ArgumentType<T> {

    Class<T> valueType();

    /** One word: letters, digits and {@code _-.+}. */
    static ArgumentType<String> word() {
        return Word.INSTANCE;
    }

    /** One word, or a quoted string with spaces. */
    static ArgumentType<String> string() {
        return QuotableString.INSTANCE;
    }

    /** Everything up to the end of the input. Must be the last argument. */
    static ArgumentType<String> greedyString() {
        return GreedyString.INSTANCE;
    }

    static ArgumentType<Integer> integer() {
        return new IntegerRange(Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    static ArgumentType<Integer> integer(int min, int max) {
        return new IntegerRange(min, max);
    }

    enum Word implements ArgumentType<String> {
        INSTANCE;

        @Override
        public Class<String> valueType() {
            return String.class;
        }
    }

    enum QuotableString implements ArgumentType<String> {
        INSTANCE;

        @Override
        public Class<String> valueType() {
            return String.class;
        }
    }

    enum GreedyString implements ArgumentType<String> {
        INSTANCE;

        @Override
        public Class<String> valueType() {
            return String.class;
        }
    }

    record IntegerRange(int min, int max) implements ArgumentType<Integer> {
        public IntegerRange {
            if (min > max) {
                throw new IllegalArgumentException("min > max: " + min + " > " + max);
            }
        }

        @Override
        public Class<Integer> valueType() {
            return Integer.class;
        }
    }
}
