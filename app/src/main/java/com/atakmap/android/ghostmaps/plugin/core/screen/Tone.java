package com.atakmap.android.ghostmaps.plugin.core.screen;

/**
 * Colour roles for screen text and swatches. Each host maps them to its
 * own palette (ATAK: the plugin's dark-pane colours in colors.xml), so a
 * light desktop theme can differ without the core knowing. Colour is only
 * ever a hint: the words always say the state too.
 */
public enum Tone {
    /** The host's default text colour (dialogs follow the host theme). */
    DEFAULT,
    /** Normal text (ATAK: text_primary). */
    TEXT,
    /** Secondary text, and a row status that needs nothing (ATAK: tone_normal). */
    DIM,
    /** Needs attention: an update, a file that isn't loaded (ATAK: tone_attention). */
    AMBER,
    /** A problem: a failed download (ATAK: tone_problem). */
    RED,
    /** All good: on the map, installed (ATAK: tone_good). */
    GREEN,
    /** Headings and the selected tab (ATAK: heading_yellow). */
    HEADING
}
