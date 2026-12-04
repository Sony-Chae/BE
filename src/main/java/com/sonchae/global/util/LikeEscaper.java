package com.sonchae.global.util;

/**
 * MySQL LIKE 패턴 이스케이프. 사용자 입력의 %, _ 를 와일드카드가 아닌 글자 그대로 찾게 한다.
 * MySQL 기본 ESCAPE 문자가 \ 이므로 \ 자체도 이스케이프한다.
 * <pre>
 * "100%" → "100\%"  (이스케이프 안 하면 "100" 이 들어간 모든 이름에 걸린다)
 * "%"    → "\%"     (이스케이프 안 하면 전체 행에 걸린다)
 * </pre>
 * 매퍼에서는 이스케이프된 값을 CONCAT('%', #{keyword}, '%') 처럼 감싸서 쓴다.
 */
public final class LikeEscaper {

    private LikeEscaper() {
    }

    public static String escape(String value) {
        if (value == null) {
            return null;
        }
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
