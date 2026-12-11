# Third-party notices

## Android org.json

`app/src/main/java/com/atakmap/android/ghostmaps/plugin/core/json/` is
Android's `org.json` implementation from the Android Open Source Project
(libcore), taken from the Maven Central sources jar
`com.vaadin.external.google:android-json:0.0.20131108.vaadin1`.

Copyright (C) 2010 The Android Open Source Project. Licensed under the
Apache License, Version 2.0; see [licenses/Apache-2.0.txt](licenses/Apache-2.0.txt).

Changes for GhostMaps: the package is renamed, `JSONObject` keeps keys in
insertion order (as current Android does), and the `\uXXXX` escape is
formatted with `Locale.US`. Each changed file says so at its top.
