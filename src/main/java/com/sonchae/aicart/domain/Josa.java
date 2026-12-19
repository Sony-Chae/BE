package com.sonchae.aicart.domain;

/** 받침에 따라 조사를 고른다 (안내 문구용). 끝의 괄호 부분 ("햇반(210g)") 은 보지 않는다 */
final class Josa {

    private static final String NO_BATCHIM_DIGITS = "2459";

    private Josa() {
    }

    /** 은/는 */
    static String eunNeun(String word) {
        return word + (hasBatchim(word) ? "은" : "는");
    }

    /** 을/를 */
    static String eulReul(String word) {
        return word + (hasBatchim(word) ? "을" : "를");
    }

    /** 와/과 */
    static String waGwa(String word) {
        return word + (hasBatchim(word) ? "과" : "와");
    }

    static boolean hasBatchim(String word) {
        String w = word.strip();
        while (w.endsWith(")") && w.contains("(")) {
            w = w.substring(0, w.lastIndexOf('(')).strip();
        }
        for (int i = w.length() - 1; i >= 0; i--) {
            char c = w.charAt(i);
            if (c >= '가' && c <= '힣') {
                return (c - '가') % 28 != 0;
            }
            if (Character.isDigit(c)) {
                return NO_BATCHIM_DIGITS.indexOf(c) < 0;
            }
            if (Character.isLetter(c)) {
                return false;
            }
        }
        return false;
    }
}
