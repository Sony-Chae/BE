package com.sonchae.aicart.domain;

import com.sonchae.global.payload.code.error.AiCartErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** 후보 더보기 커서. "묶음:맞는정도:함량:이름길이:id" 를 Base64URL 로 감싼 불투명 문자열 (함량이 없으면 빈 칸). */
public final class CandidateCursor {

    private static final String DELIMITER = ":";

    private CandidateCursor() {
    }

    public static String encode(CandidateKey key) {
        String raw = key.batch() + DELIMITER + key.fitRank() + DELIMITER + (key.ratio() == null ? "" : key.ratio().toString())
                + DELIMITER + key.nameLength() + DELIMITER + key.productId();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public static CandidateKey decode(String encoded) {
        try {
            String[] parts = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8).split(DELIMITER, -1);
            if (parts.length != 5) {
                throw new GeneralException(AiCartErrorCode._INVALID_CURSOR);
            }
            Double ratio = parts[2].isEmpty() ? null : Double.valueOf(parts[2]);
            return new CandidateKey(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), ratio,
                    Integer.parseInt(parts[3]), Long.parseLong(parts[4]));
        } catch (IllegalArgumentException e) { // Base64 오류, 숫자 형식 오류
            throw new GeneralException(AiCartErrorCode._INVALID_CURSOR);
        }
    }
}
