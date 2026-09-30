package com.smartpark.domain.chat.service;

import java.text.Normalizer;
import java.util.Locale;

/** Small, deterministic intent router used before retrieval/model invocation. */
public final class ChatIntentClassifier {
    private ChatIntentClassifier() { }

    public enum Intent { HOURS, REFUND, PAYMENT, TICKETS, PARKS, GENERAL }

    public static Intent classify(String question) {
        String value = fold(question);
        if (containsAny(value, "hoan ve", "hoan tien", "refund", "doi ve")) return Intent.REFUND;
        if (containsAny(value, "mo cua", "dong cua", "gio hoat dong", "may gio")) return Intent.HOURS;
        if (containsAny(value, "thanh toan", "payos", "chuyen khoan", "quet ma", "phuong thuc tra")) return Intent.PAYMENT;
        if (containsAny(value, "loai ve", "gia ve", "mua ve", "dat ve", "ticket", "ve nao")) return Intent.TICKETS;
        if (containsAny(value, "khu vui choi", "cong vien", "dia diem", "zone")) return Intent.PARKS;
        return Intent.GENERAL;
    }

    public static String fold(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    private static boolean containsAny(String value, String... candidates) {
        for (String candidate : candidates) if (value.contains(candidate)) return true;
        return false;
    }
}
