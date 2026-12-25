# OpenTTD para Android e Samsung DeX

Este port experimental gera um APK `arm64-v8a` para Android 8 ou posterior,
destinado ao Galaxy S23 em DeX com mouse e teclado físicos. O uso em um S23 real,
incluindo redimensionamento de janela e entrada no monitor externo, precisa ser
testado no dispositivo. Não há interface adaptada para toque.
O teclado virtual e os métodos de entrada (IME) ficam desativados na janela do
jogo para evitar eventos duplicados; é necessário um teclado físico para digitar.

O jogo tenta capturar o mouse ao iniciar. A velocidade inicial durante a captura
é 3x; use **Ctrl+Shift+U** para aumentar ou **Ctrl+Shift+D** para diminuir, em
passos de 0,5x, entre 0,5x e 8x. A velocidade escolhida é salva e
restaurada ao abrir o jogo. Pressione **Ctrl+Shift+M** para liberar ou capturar novamente o
ponteiro; a captura também é liberada ao trocar de aplicativo e solicitada
novamente ao voltar ao jogo, caso estivesse ativa. Ela depende do suporte do
Android/DeX ao modo relativo de mouse.

O APK inclui SDL 3 e o conjunto gráfico livre OpenGFX. Configurações e saves
ficam em `Android/data/org.openttd.dex/files/openttd/` no armazenamento
interno compartilhado, sem solicitar permissão para todos os arquivos. O Android
pode bloquear o acesso a `Android/data` pelo gerenciador de arquivos do próprio
telefone; use um computador com ADB para copiá-los. A desinstalação ainda pode
apagar essa pasta. Ao atualizar uma instalação com a mesma chave, dados antigos
do armazenamento privado são copiados sem apagar o original; um conflito de
arquivos interrompe a inicialização em vez de sobrescrever saves.

Para importar saves e cenários baixados para `Downloads`, abra o jogo e pressione
**Ctrl+Shift+I** no teclado. No seletor do Android, abra `Downloads`, selecione
um ou mais saves `.sav` ou cenários `.scn` e confirme. Eles são copiados para
as respectivas pastas do jogo; arquivos existentes não são sobrescritos.
Feche e abra novamente a janela de carregar para atualizar a lista. Arquivos `.zip` precisam ser
extraídos antes da importação.

A compilação atual não inclui libcurl, FreeType, libpng ou suporte de música
MIDI; isso limita recursos online baseados em HTTP, fontes TrueType e capturas PNG. Recursos que dependem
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
fixadas de SDL, XZ (liblzma) e OpenGFX, confere seus checksums e usa o Gradle wrapper do SDL.
`bash os/android/build.sh release` produz um APK não assinado, que deve ser
alinhado e assinado antes da instalação.

## Preservar saves da primeira versão de teste

O primeiro APK de teste usou uma chave temporária que não foi guardada. Uma
versão assinada com outra chave não pode atualizá-lo. **Não desinstale o APK
antigo antes de fazer backup**: a desinstalação apaga seus dados privados.

Com depuração USB autorizada e o SDK Platform Tools instalado no computador,
feche o jogo, conecte o celular e execute:

```sh
adb exec-out run-as org.openttd.dex tar -cf - -C files openttd > openttd-backup.tar
tar -tf openttd-backup.tar
```

Confirme que a lista inclui seus saves. Somente depois de verificar e guardar o
backup, desinstale o APK antigo, instale o novo e abra-o uma vez para criar as
pastas. Feche o jogo e restaure os saves com:

```sh
mkdir -p openttd-backup
tar -xf openttd-backup.tar -C openttd-backup
adb push openttd-backup/openttd/save/. /sdcard/Android/data/org.openttd.dex/files/openttd/save/
```

Os comandos preservam a pasta de saves, incluindo autosaves; outros dados do
backup devem ser copiados separadamente se necessários. Se o backup falhar ou
estiver vazio, não desinstale o aplicativo antigo.
