package com.atakmap.android.ghostmaps.plugin.core.screen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A row of tabs. Tapping one passes its {@link Tab#action} back. A tab that
 * needs {@link Tab#attention} is coloured so even when it isn't selected
 * (ATAK: amber; selected: heading colour and bold; others: plain).
 */
public final class Tabs extends Item {

    public static final class Tab {
        public final String action;
        public final String label;
        public final boolean selected;
        public final boolean attention;
        /** What a screen reader says for it. */
        public final String description;

        public Tab(String action, String label, boolean selected, boolean attention,
                String description) {
            this.action = action;
            this.label = label;
            this.selected = selected;
            this.attention = attention;
            this.description = description;
        }
    }

    public final List<Tab> tabs;

    public Tabs(List<Tab> tabs) {
        super(null);
        this.tabs = Collections.unmodifiableList(new ArrayList<>(tabs));
    }
}
