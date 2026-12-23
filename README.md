# Gandalf TV / CentralTV

Launcher Android TV com áreas de canais ao vivo, filmes, séries, jogos e configurações.

## Conteúdo

- `app/`: código-fonte Kotlin do aplicativo.
- `playlists/`: cópias das playlists M3U8 usadas pelo app.
- `release/`: APK local preparado para publicação em GitHub Release; não é versionado.

## Build

Com JDK 21, Android SDK e Gradle configurados:

```powershell
gradle assembleDebug
```

O APK é gerado em `app/build/outputs/apk/debug/app-debug.apk`.

## Atualização automática

`update.json` informa ao aplicativo a versão disponível, URL do APK, tamanho e SHA-256. Ao publicar uma versão nova, atualize `versionCode`/`versionName`, gere o APK, recalcule o hash, ajuste `update.json` com a URL da tag correspondente e publique o APK na Release com o nome `GandalfTV-debug.apk`.

Opcionalmente, defina `CENTRALTV_BUILD_DIR` para redirecionar a pasta de build:

```powershell
$env:CENTRALTV_BUILD_DIR='C:\caminho\build'
gradle assembleDebug
```

## Observação sobre playlists

Os arquivos em `playlists/` são snapshots independentes hospedados neste repositório. O aplicativo baixa essas cópias por `raw.githubusercontent.com` e consulta a pasta `playlists/` pela API do GitHub para detectar alterações sem depender do repositório de terceiros.
