package com.ucucraft.utils.modules;

import com.ucucraft.countries.api.CountriesAPI;
import com.ucucraft.countries.api.CountriesProvider;
import com.ucucraft.countries.api.CountryView;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.entity.Player;

import java.util.Locale;

/**
 * What the tab list shows from Countries: the player's country in the colour of
 * its rating and whether they are away; and, for combat tagging, who is whose countryman. Only loaded while Countries is enabled.
 */
final class CountriesTab {

    private final CountriesAPI api;
    private boolean oldCountryApi;

    private CountriesTab(CountriesAPI api) {
        this.api = api;
    }

    /** The Countries API, or null when Countries is not running. */
    static CountriesTab find() {
        CountriesAPI api = CountriesProvider.get();
        return api == null ? null : new CountriesTab(api);
    }

    /** The player's country, or null without one. */
    CountryView country(Player player) {
        return api.getCountryOf(player).orElse(null);
    }

    /** The colour of the country's own rating, the average of its citizens'; null when there is none. */
    TextColor countryColour(CountryView country) {
        if (oldCountryApi) return null;
        try {
            return parse(api.getCountryRatingColor(country.id()));
        } catch (LinkageError e) {
            // A Countries build from before getCountryRatingColor: tags keep the language file's colour.
            oldCountryApi = true;
            return null;
        }
    }

    /** Whether both players belong to the same country. */
    boolean sameCountry(Player a, Player b) {
        CountryView country = country(a);
        return country != null && country.members().contains(b.getUniqueId());
    }

    boolean afk(Player player) {
        return api.isAfk(player);
    }

    /** A colour name such as {@code dark_red} or a {@code #rrggbb} value; null for anything else. */
    static TextColor parse(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String value = raw.trim();
        if (value.startsWith("#")) return TextColor.fromHexString(value);
        return NamedTextColor.NAMES.value(value.toLowerCase(Locale.ROOT).replace("grey", "gray"));
    }
}
