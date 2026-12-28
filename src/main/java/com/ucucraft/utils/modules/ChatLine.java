package com.ucucraft.utils.modules;

import java.util.Locale;

/** Which channel a chat line goes to and what is left of it: {@code !hello} is a global hello. */
record ChatLine(Channel channel, String text) {

    enum Channel {
        LOCAL, GLOBAL, COUNTRY;

        String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        static Channel of(String id, Channel otherwise) {
            for (Channel channel : values()) if (channel.id().equalsIgnoreCase(id)) return channel;
            return otherwise;
        }
    }

    /** A line of nothing but marks, such as "!!!", keeps its first one and stays in the usual channel. */
    static ChatLine read(String raw, String globalPrefix, Channel usual) {
        if (!globalPrefix.isEmpty() && raw.startsWith(globalPrefix)) {
            String rest = raw.substring(globalPrefix.length()).strip();
            if (rest.codePoints().anyMatch(Character::isLetterOrDigit)) return new ChatLine(Channel.GLOBAL, rest);
        }
        return new ChatLine(usual, raw);
    }
}
