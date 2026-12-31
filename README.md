# HiveEditor
Editor de níveis HiveScript (código, editor visual e preview). Java 17.

- `core/`: preview (LuaJ) e geração de código
- `desktop/`: Swing (JAR, Windows, Linux)
- `android/`: APK

Envie ao GitHub: os arquivos compilados aparecem em Actions > build > Artifacts.
Local: `gradle :desktop:jar`

Limitações: o preview é aproximado e não gera `.gdlvl`.
