package com.ucucraft.utils.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ucucraft.utils.modules.ChatLine.Channel;
import org.junit.jupiter.api.Test;

class ChatLineTest {

    @Test void thePrefixMakesALineGlobal() {
        assertEquals(new ChatLine(Channel.GLOBAL, "привіт"), ChatLine.read("! привіт", "!", Channel.LOCAL));
        assertEquals(new ChatLine(Channel.GLOBAL, "hi!"), ChatLine.read("!hi!", "!", Channel.COUNTRY));
        assertEquals(new ChatLine(Channel.COUNTRY, "secret"), ChatLine.read("secret", "!", Channel.COUNTRY));
    }

    @Test void marksAloneAreNotGlobal() {
        assertEquals(new ChatLine(Channel.LOCAL, "!!!"), ChatLine.read("!!!", "!", Channel.LOCAL));
        assertEquals(new ChatLine(Channel.LOCAL, "!hi"), ChatLine.read("!hi", "", Channel.LOCAL));
    }
}
