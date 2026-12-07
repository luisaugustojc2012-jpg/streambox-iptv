name: Build APK

on:
  push:
    branches: [main]
  workflow_dispatch:

permissions:
  contents: write

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4

      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: "17"

      - uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: "8.7"

      - name: Compilar APK
        run: gradle assembleRelease --no-daemon --stacktrace

      - name: Renomear APK
        run: cp build/outputs/apk/release/app-release.apk StreamBox.apk

      - uses: actions/upload-artifact@v4
        with:
          name: StreamBox-apk
          path: StreamBox.apk

      - name: Publicar release com o APK
        env:
          GH_TOKEN: ${{ github.token }}
        run: |
          gh release create "v1.0.${{ github.run_number }}" StreamBox.apk \
            --title "StreamBox v1.0.${{ github.run_number }}" \
            --notes "APK gerado automaticamente."
