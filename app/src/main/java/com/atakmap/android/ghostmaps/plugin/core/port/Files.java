package com.atakmap.android.ghostmaps.plugin.core.port;

import java.io.File;

/** The folders GhostMaps works in, as the host lays them out. */
public interface Files {

    /** In {@link #dataDir()}: what GhostMaps installed (the install records). */
    String INSTALLED_JSON = "installed.json";
    /** In {@link #dataDir()}: downloads in progress. */
    String DOWNLOADS = "downloads";

    /**
     * GhostMaps' own data: the saved listing, installed.json, partial
     * downloads and the troubleshooting report (ATAK: atak/tools/ghostmaps).
     */
    File dataDir();

    /** Where installed map layers and icon sets are kept (ATAK: atak/GhostMaps). */
    File installDir();
}
