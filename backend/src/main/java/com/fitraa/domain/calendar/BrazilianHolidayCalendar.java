package com.fitraa.domain.calendar;

import com.fitraa.domain.model.AppLanguage;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Pure-domain Brazilian calendar holiday resolver (2020–2100).
 *
 * Includes all 10 official Brazilian federal holidays (including Law 14.759/2023 —
 * Dia Nacional de Zumbi e da Consciência Negra on Nov 20) plus major movable dates
 * where commercial gyms in Brazil typically close or severely restrict hours
 * (Carnaval Tuesday, Sexta-Feira Santa, Páscoa, Corpus Christi).
 */
public final class BrazilianHolidayCalendar {

    public enum HolidayCategory {
        NATIONAL,
        OPTIONAL_GYM_CLOSED,
        COMMEMORATIVE
    }

    public record BrazilianHoliday(
            LocalDate date,
            String namePt,
            String nameEn,
            String nameEs,
            HolidayCategory category,
            boolean gymTypicallyClosed
    ) {
        public String localizedName(AppLanguage lang) {
            if (lang == AppLanguage.EN) {
                return nameEn;
            }
            if (lang == AppLanguage.ES) {
                return nameEs;
            }
            return namePt;
        }
    }

    private BrazilianHolidayCalendar() {
    }

    /**
     * Computes Easter Sunday using the Meeus/Jones/Butcher Gregorian algorithm.
     */
    public static LocalDate computeEasterSunday(int year) {
        int a = year % 19;
        int b = year / 100;
        int c = year % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int month = (h + l - 7 * m + 114) / 31;
        int day = ((h + l - 7 * m + 114) % 31) + 1;
        return LocalDate.of(year, month, day);
    }

    public static Map<LocalDate, BrazilianHoliday> getHolidaysForYear(int year) {
        Map<LocalDate, BrazilianHoliday> map = new LinkedHashMap<>();

        LocalDate easter = computeEasterSunday(year);
        LocalDate carnivalMonday = easter.minusDays(48);
        LocalDate carnivalTuesday = easter.minusDays(47);
        LocalDate goodFriday = easter.minusDays(2);
        LocalDate corpusChristi = easter.plusDays(60);

        add(map, LocalDate.of(year, 1, 1),
                "Confraternização Universal (Ano-Novo)", "New Year's Day", "Año Nuevo",
                HolidayCategory.NATIONAL, true);

        add(map, carnivalMonday,
                "Carnaval (Segunda-Feira)", "Carnival Monday", "Lunes de Carnaval",
                HolidayCategory.OPTIONAL_GYM_CLOSED, false);

        add(map, carnivalTuesday,
                "Carnaval (Terça-Feira)", "Carnival Tuesday", "Martes de Carnaval",
                HolidayCategory.OPTIONAL_GYM_CLOSED, true);

        add(map, goodFriday,
                "Sexta-Feira Santa (Paixão de Cristo)", "Good Friday", "Viernes Santo",
                HolidayCategory.NATIONAL, true);

        add(map, easter,
                "Domingo de Páscoa", "Easter Sunday", "Domingo de Pascua",
                HolidayCategory.COMMEMORATIVE, true);

        add(map, LocalDate.of(year, 4, 21),
                "Tiradentes", "Tiradentes Day", "Día de Tiradentes",
                HolidayCategory.NATIONAL, true);

        add(map, LocalDate.of(year, 5, 1),
                "Dia do Trabalho", "Labor Day", "Día del Trabajador",
                HolidayCategory.NATIONAL, true);

        add(map, corpusChristi,
                "Corpus Christi", "Corpus Christi", "Corpus Christi",
                HolidayCategory.OPTIONAL_GYM_CLOSED, true);

        add(map, LocalDate.of(year, 9, 7),
                "Independência do Brasil", "Brazil Independence Day", "Independencia de Brasil",
                HolidayCategory.NATIONAL, true);

        add(map, LocalDate.of(year, 10, 12),
                "Nossa Senhora Aparecida", "Our Lady of Aparecida", "Nuestra Señora de Aparecida",
                HolidayCategory.NATIONAL, true);

        add(map, LocalDate.of(year, 11, 2),
                "Finados", "All Souls' Day", "Día de los Difuntos",
                HolidayCategory.NATIONAL, true);

        add(map, LocalDate.of(year, 11, 15),
                "Proclamação da República", "Republic Proclamation Day", "Proclamación de la República",
                HolidayCategory.NATIONAL, true);

        add(map, LocalDate.of(year, 11, 20),
                "Dia Nacional de Zumbi e da Consciência Negra", "Black Consciousness Day", "Día de la Conciencia Negra",
                HolidayCategory.NATIONAL, true);

        add(map, LocalDate.of(year, 12, 25),
                "Natal", "Christmas Day", "Navidad",
                HolidayCategory.NATIONAL, true);

        return map;
    }

    public static Optional<BrazilianHoliday> findHoliday(LocalDate date) {
        if (date == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(getHolidaysForYear(date.getYear()).get(date));
    }

    private static void add(
            Map<LocalDate, BrazilianHoliday> map,
            LocalDate date,
            String pt,
            String en,
            String es,
            HolidayCategory category,
            boolean gymClosed
    ) {
        map.put(date, new BrazilianHoliday(date, pt, en, es, category, gymClosed));
    }
}
