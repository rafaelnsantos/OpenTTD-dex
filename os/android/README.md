# OpenTTD para Android e Samsung DeX

Este port experimental gera um APK `arm64-v8a` para Android 8 ou posterior,
destinado ao Galaxy S23 em DeX com mouse e teclado físicos. O uso em um S23 real,
incluindo redimensionamento de janela e entrada no monitor externo, precisa ser
testado no dispositivo. Não há interface adaptada para toque.

O APK inclui SDL 3 e o conjunto gráfico livre OpenGFX. Os arquivos de jogo,
configurações e saves ficam no armazenamento privado do aplicativo: removê-lo
pode apagar os saves. A compilação atual não inclui libcurl, FreeType, liblzma,
libpng ou suporte de música MIDI; isso limita recursos online baseados em HTTP,
fontes TrueType, leitura de saves LZMA e capturas PNG. Recursos que dependem
dessas bibliotecas não devem ser considerados disponíveis.

## GitHub Actions

Após disponibilizar estas alterações na branch padrão, abra **Actions > Android
DeX > Run workflow** e execute sem marcar `publish` para obter um APK de
depuração nos artefatos da execução. Ele é assinado pela chave de depuração
criada no runner e serve apenas para testes. Chaves de depuração podem mudar
entre execuções, impedindo a atualização de um APK anterior.

Para publicar, configure os seguintes **Actions secrets** no repositório:

- `ANDROID_KEYSTORE_BASE64`: arquivo do keystore codificado em base64.
- `ANDROID_KEYSTORE_PASSWORD`: senha do keystore.
- `ANDROID_KEY_ALIAS`: alias da chave.
- `ANDROID_KEY_PASSWORD`: senha da chave.

Guarde o keystore e as senhas em local seguro: futuras atualizações precisam da
mesma chave. Não faça commit desses dados. A publicação ocorre ao enviar uma tag
`dex-v*` ou ao executar o workflow com `publish` marcado e uma tag **existente**
que aponte para o commit selecionado. O workflow assina e verifica o APK antes
de criar a release; não substitui uma release que já exista. Sem os secrets, a
publicação falha explicitamente.

Para criar um keystore, o `keytool` do JDK pode gerar uma chave
interativamente: `keytool -genkeypair -v -keystore openttd-release.jks -alias openttd -keyalg RSA -keysize 3072 -validity 10000`.
Codifique o arquivo com `base64 -w 0 openttd-release.jks` e cadastre a saída
como `ANDROID_KEYSTORE_BASE64`; cadastre as senhas e o alias nos demais secrets.
Não compartilhe a saída de base64.

## Compilação local em Linux x86-64

Instale Java 17, CMake, Ninja, compilador C++20, Python 3, Git, curl e unzip.
Configure `ANDROID_HOME` para o Android SDK com platform 35, build-tools 35.0.0
e NDK 27.2.12479018 instalados. Execute `bash os/android/build.sh debug`; o APK
fica em `os/android/app/build/outputs/apk/debug/`. O script baixa versões
fixadas de SDL e OpenGFX, confere seus checksums e usa o Gradle wrapper do SDL.
`bash os/android/build.sh release` produz um APK não assinado, que deve ser
alinhado e assinado antes da instalação.
