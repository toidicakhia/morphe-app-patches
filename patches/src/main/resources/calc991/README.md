# CalcES 7.8.4.99 — PairIP VM state

These files are specific to `advanced.scientific.calculator.calc991.plus`
version 7.8.4.99 (version code 20261229). Keep them in sync with the app
version declared in `CALC991_COMPATIBILITY`.

## `vm-strings.tsv`

One row for each static `String` field that the PairIP startup VM populated
at runtime, captured from a working install:

```
L<class/descriptor>;<TAB><field name><TAB><base64(value)>
```

Base64 is used because the values contain tabs, newlines, quotes and
non-ASCII text. The patch writes each value as the field's dex
`initial_value`, which is applied when the class is loaded, before any
class initializer runs.

## `vm-bridge.dex`

The 16 `...$c20200603xx` bridge classes that the VM generated in memory
(`InMemoryDexClassLoader`, 43,056 bytes). The app's obfuscated lifecycle
stubs call `Method.invoke()` on fields that point at these classes, so the
classes must exist in the APK when the VM is removed.

The dex was captured from the `InMemoryDexClassLoader` dex buffer of a
working install (`md5 a5e7ad3f2b281b90c3cd20245e5a9d2b`).
