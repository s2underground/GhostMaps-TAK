# Test copy of Android's org.json

These files are Android's own `org.json` (AOSP libcore, Apache License 2.0),
taken from the Maven Central sources jar
`com.vaadin.external.google:android-json:0.0.20131108.vaadin1`.

The plugin's JVM unit tests run without Android, where `org.json` is only a
stub. Until Nov 2026 the tests used json-java (`org.json:json`), which
behaves differently from the device (key order, `\/` escaping, `optString`
of a JSON null), so the tests recorded files the device never writes. This
copy makes the tests write exactly what the device writes.

Changes from the jar:
- `JSONObject` keeps keys in insertion order (`LinkedHashMap`), as current
  Android does.
- The `\uXXXX` escape is formatted with `Locale.US`.

Test code only: it is not part of the plugin.
