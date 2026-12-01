package ru.sanatorium.util;

/**
 * Согласование слова с числом по правилам русского языка:
 * 1 запись, 2 записи, 5 записей; 11-14 - всегда «записей».
 */
public final class Plural {

    private Plural() {
    }

    /**
     * Нужная форма слова для числа.
     *
     * @param n    число
     * @param one  форма для 1, 21, 31...: «запись»
     * @param few  форма для 2-4, 22-24...: «записи»
     * @param many форма для 0, 5-20, 25...: «записей»
     * @return подходящая форма слова
     */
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

    /**
     * Число вместе со словом в нужной форме, например «2 ночи».
     *
     * @param n    число
     * @param one  форма для 1
     * @param few  форма для 2-4
     * @param many форма для 5 и больше
     * @return строка «число слово»
     */
    public static String of(long n, String one, String few, String many) {
        return n + " " + word(n, one, few, many);
    }

    /**
     * @param n число ночей
     * @return например «1 ночь», «3 ночи», «7 ночей»
     */
    public static String nights(long n) {
        return of(n, "ночь", "ночи", "ночей");
    }

    /**
     * @param n число мест
     * @return например «1 место», «2 места», «5 мест»
     */
    public static String places(long n) {
        return of(n, "место", "места", "мест");
    }
}
