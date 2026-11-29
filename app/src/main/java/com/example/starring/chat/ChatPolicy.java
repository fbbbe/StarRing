package com.example.starring.chat;

import androidx.annotation.Nullable;

import java.util.Calendar;
import java.util.Date;

/**
 * 채팅 메시지 검사 (rules와 같은 기준: text 1~500자, imageUrl은 Cloudinary 주소).
 * 앞뒤 공백은 잘라서 보낸다.
 * 글자 수는 rules의 string.size()와 같은 UTF-16 길이(String.length) — 에뮬레이터로 확인:
 * 이모지(🌟)는 2자로 세어 250개까지 허용, 251개는 거부.
 */
public final class ChatPolicy {

    public static final int MAX_LENGTH = 500;

    /** 사진 메시지 주소 (rules와 같은 형식). Cloudinary cloud = PlanetCreateActivity의 CLOUD_NAME */
    public static final String IMAGE_URL_PREFIX = "https://res.cloudinary.com/ldwhbckg/image/upload/";
    public static final int MAX_IMAGE_URL_LENGTH = 500;

    /** 업로드 전 리사이즈: 긴 변 최대 px */
    public static final int IMAGE_MAX_EDGE = 1080;

    private static final String UPLOAD_SEGMENT = "/image/upload/";
    /** 말풍선 썸네일용 Cloudinary 변환 (긴 변 480px 이하로만 줄임) */
    private static final String THUMB_TRANSFORM = "c_limit,w_480,h_480/";

    private ChatPolicy() {
    }

    /** 보낼 텍스트 (앞뒤 공백 제거). 보낼 수 없으면 null */
    @Nullable
    public static String normalize(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (text.length() < 1 || text.length() > MAX_LENGTH) {
            return null;
        }
        return text;
    }

    /** 보낼 때 세는 글자 수 (앞뒤 공백 제외, rules와 같은 UTF-16 길이) */
    public static int length(@Nullable String raw) {
        return raw == null ? 0 : raw.trim().length();
    }

    /** rules의 imageUrl 형식 검사와 같은 기준 */
    public static boolean isValidImageUrl(@Nullable String url) {
        if (url == null || url.length() > MAX_IMAGE_URL_LENGTH
                || !url.startsWith(IMAGE_URL_PREFIX) || url.length() == IMAGE_URL_PREFIX.length()) {
            return false;
        }
        // rules 정규식 [!-~]+ 와 같음: 공백 없는 ASCII 출력 문자만
        for (int i = 0; i < url.length(); i++) {
            char c = url.charAt(i);
            if (c < '!' || c > '~') {
                return false;
            }
        }
        return true;
    }

    /** 말풍선용 작은 사진 주소. Cloudinary 주소가 아니면 그대로 */
    public static String thumbnailUrl(String url) {
        int at = url.indexOf(UPLOAD_SEGMENT);
        if (at < 0) {
            return url;
        }
        int insert = at + UPLOAD_SEGMENT.length();
        return url.substring(0, insert) + THUMB_TRANSFORM + url.substring(insert);
    }

    /** 리사이즈 배율: 긴 변이 IMAGE_MAX_EDGE를 넘을 때만 줄임 (키우지 않음) */
    public static float resizeScale(int width, int height) {
        int longEdge = Math.max(width, height);
        return longEdge <= IMAGE_MAX_EDGE ? 1f : (float) IMAGE_MAX_EDGE / longEdge;
    }

    /**
     * 같은 묶음인지: 같은 사람이 같은 날·같은 분에 연달아 보낸 메시지.
     * 묶음 안에서는 시간을 마지막 메시지에만 표시한다.
     */
    public static boolean sameGroup(@Nullable String prevSender, @Nullable Date prevTime,
                                    @Nullable String sender, @Nullable Date time) {
        if (prevSender == null || !prevSender.equals(sender) || prevTime == null || time == null) {
            return false;
        }
        Calendar a = Calendar.getInstance();
        Calendar b = Calendar.getInstance();
        a.setTime(prevTime);
        b.setTime(time);
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
                && a.get(Calendar.HOUR_OF_DAY) == b.get(Calendar.HOUR_OF_DAY)
                && a.get(Calendar.MINUTE) == b.get(Calendar.MINUTE);
    }

    /** 상대가 읽었는지: 상대의 lastReadAt이 메시지 시각 이후 (둘 다 서버 시각) */
    public static boolean isReadBy(@Nullable Date createdAt, @Nullable Date partnerLastReadAt) {
        return createdAt != null && partnerLastReadAt != null && !createdAt.after(partnerLastReadAt);
    }
}
