package ru.sanatorium.util;

/**
 * Согласование слова с числом по правилам русского языка:
 * 1 запись, 2 записи, 5 записей; 11-14 - всегда «записей».
 */
public final class Plural {

    private Plural() {
    }

    /** Нужная форма слова для числа n: one - «1 запись», few - «2 записи», many - «5 записей». */
    public static String word(long n, String one, String few, String many) {
        long abs = Math.abs(n) % 100;
        long last = abs % 10;
        if (abs >= 11 && abs <= 14) {
            return many;
        }
        if (last == 1) {
            return one;
        }
        if (last >= 2 && last <= 4) {
            return few;
        }
        return many;
    }

    /** Число вместе со словом в нужной форме, например «2 ночи». */
    public static String of(long n, String one, String few, String many) {
        return n + " " + word(n, one, few, many);
    }

    public static String nights(long n) {
        return of(n, "ночь", "ночи", "ночей");
    }

    public static String places(long n) {
        return of(n, "место", "места", "мест");
    }
}
