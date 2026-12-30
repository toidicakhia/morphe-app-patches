# TV360: PairIP VM state

These files are specific to `com.viettel.tv360` version `6.7.4` (version code 692). Keep them in sync with the version declared in `TV360_COMPATIBILITY`.

## `vm-strings.tsv`

One row for each static `String` field that the PairIP startup VM populated at runtime, captured from a working stock install:

```
L<class/descriptor>;<TAB><field name><TAB><base64(value)>
```

Base64 is used because the values contain tabs, newlines, quotes and non-ASCII text. The patch writes each value as the field's dex `initial_value`, which is applied when the class is loaded, before any class initializer runs.

## `vm-bridge.dex`

The 20 `...$c20200603xx` bridge classes that the VM generated in memory with `InMemoryDexClassLoader`, extracted from the encrypted startup asset `assets/RluPLvL81MV3S8VC` (the embedded dex starts at the `dex\n` magic at offset 282757, size 52112 bytes). The app's obfuscated lifecycle stubs call `Method.invoke()` on fields that point at these classes, so the classes must exist in the APK when the VM is removed.
