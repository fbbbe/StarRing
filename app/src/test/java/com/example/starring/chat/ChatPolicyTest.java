package com.example.starring.chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;
import java.util.Date;

public class ChatPolicyTest {

    private static String repeat(String s, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) {
            sb.append(s);
        }
        return sb.toString();
    }

    @Test
    public void emptyOrBlank_rejected() {
        assertNull(ChatPolicy.normalize(null));
        assertNull(ChatPolicy.normalize(""));
        assertNull(ChatPolicy.normalize("   \n\t "));
    }

    @Test
    public void trimsSurroundingWhitespace() {
        assertEquals("안녕", ChatPolicy.normalize("  안녕 \n"));
        assertEquals("a\nb", ChatPolicy.normalize("a\nb"));
    }

    @Test
    public void maxLength_500() {
        assertEquals(500, ChatPolicy.normalize(repeat("가", 500)).length());
        assertNull(ChatPolicy.normalize(repeat("가", 501)));
        // 공백을 잘라낸 뒤 500자면 허용
        assertEquals(500, ChatPolicy.normalize("  " + repeat("a", 500) + "  ").length());
    }

    @Test
    public void emojiCountsAsTwo_sameAsRules() {
        // rules string.size()와 같은 기준 (에뮬레이터: 이모지 250개 허용, 251개 거부)
        String star = "🌟"; // 🌟 (UTF-16 두 칸)
        assertEquals(2, ChatPolicy.length(star));
        assertEquals(500, ChatPolicy.normalize(repeat(star, 250)).length());
        assertNull(ChatPolicy.normalize(repeat(star, 251)));
        assertNull(ChatPolicy.normalize(repeat(star, 250) + "가"));
    }

    @Test
    public void imageUrl_onlyOurCloudinary() {
        String ok = "https://res.cloudinary.com/ldwhbckg/image/upload/v1764400000/abc.jpg";
        assertTrue(ChatPolicy.isValidImageUrl(ok));
        assertFalse(ChatPolicy.isValidImageUrl(null));
        assertFalse(ChatPolicy.isValidImageUrl(ChatPolicy.IMAGE_URL_PREFIX));
        assertFalse(ChatPolicy.isValidImageUrl("http://res.cloudinary.com/ldwhbckg/image/upload/a.jpg"));
        assertFalse(ChatPolicy.isValidImageUrl("https://res.cloudinary.com/other/image/upload/a.jpg"));
        assertFalse(ChatPolicy.isValidImageUrl("https://evil.example/https://res.cloudinary.com/ldwhbckg/image/upload/a.jpg"));
        assertFalse(ChatPolicy.isValidImageUrl(ok + " x"));
        assertFalse(ChatPolicy.isValidImageUrl(ChatPolicy.IMAGE_URL_PREFIX + "사진.jpg"));
        assertFalse(ChatPolicy.isValidImageUrl(ChatPolicy.IMAGE_URL_PREFIX + repeat("a", 500)));
    }

    @Test
    public void thumbnailUrl_insertsTransform() {
        assertEquals("https://res.cloudinary.com/ldwhbckg/image/upload/c_limit,w_480,h_480/v1/a.jpg",
                ChatPolicy.thumbnailUrl("https://res.cloudinary.com/ldwhbckg/image/upload/v1/a.jpg"));
        assertEquals("https://example.com/a.jpg", ChatPolicy.thumbnailUrl("https://example.com/a.jpg"));
    }

    @Test
    public void resizeScale_longEdge1080_neverUpscale() {
        assertEquals(1f, ChatPolicy.resizeScale(800, 600), 0f);
        assertEquals(1f, ChatPolicy.resizeScale(1080, 1080), 0f);
        assertEquals(0.25f, ChatPolicy.resizeScale(3000, 4320), 0.0001f);
        assertEquals(1080, Math.round(4032 * ChatPolicy.resizeScale(4032, 3024)));
    }

    private static Date at(int hour, int minute, int second) {
        Calendar c = Calendar.getInstance();
        c.set(2026, Calendar.NOVEMBER, 29, hour, minute, second);
        return c.getTime();
    }

    @Test
    public void sameGroup_sameSenderSameMinute() {
        assertTrue(ChatPolicy.sameGroup("a", at(10, 5, 1), "a", at(10, 5, 59)));
        assertFalse(ChatPolicy.sameGroup("a", at(10, 5, 59), "a", at(10, 6, 0)));
        assertFalse(ChatPolicy.sameGroup("a", at(10, 5, 1), "b", at(10, 5, 2)));
        assertFalse(ChatPolicy.sameGroup(null, at(10, 5, 1), "a", at(10, 5, 2)));
        assertFalse(ChatPolicy.sameGroup("a", null, "a", at(10, 5, 2)));
    }

    @Test
    public void isReadBy_partnerLastReadAt() {
        assertFalse(ChatPolicy.isReadBy(at(10, 0, 0), null));
        assertFalse(ChatPolicy.isReadBy(null, at(10, 0, 0)));
        assertFalse(ChatPolicy.isReadBy(at(10, 0, 1), at(10, 0, 0)));
        assertTrue(ChatPolicy.isReadBy(at(10, 0, 0), at(10, 0, 0)));
        assertTrue(ChatPolicy.isReadBy(at(9, 59, 0), at(10, 0, 0)));
    }
}
