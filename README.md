# Music Cloud Player

Aplicativo Android para ouvir as suas músicas do Google Drive, organizadas por
pastas, com favoritos, gêneros, playlists locais, letras (inclusive sincronizadas,
em modo karaokê) e download para ouvir offline.

- Pacote: `com.easyconsultoria.musiccloudplayer`
- Versão atual do código: 2.9 (versionCode 20)
- Android mínimo: API 24 · compile/target SDK 34
- Permissão do Drive: somente leitura — o app não altera nem apaga arquivos da nuvem.
- Perfil, favoritos, letras, gêneros, playlists e downloads ficam salvos no
  aparelho e são mantidos quando uma versão nova é instalada por cima.

## Atualização pelo app

Em **Ajustes** e em **Sobre** há o botão **Verificar atualização**. Ao abrir, o
app também procura uma versão nova no máximo uma vez por dia (se não encontrar
ou estiver sem internet, não mostra nada). A consulta é feita na release mais
recente deste repositório no GitHub:

```
https://api.github.com/repos/cloudplayerm-bot/music-cloud-player/releases/latest
```

Para publicar uma versão nova: crie uma release com tag maior que a versão
instalada (ex.: `v3.0`), escreva as novidades no texto da release e anexe o
arquivo `.apk`. Quem tiver o app vê as novidades e pode baixar e instalar pelo
próprio app. Nenhum token fica embutido no aplicativo.

## Como compilar

Pré-requisitos:

- JDK 17
- Android SDK com a plataforma 34 (e build-tools 34)
- Gradle 8.7 (o projeto usa o Android Gradle Plugin 8.5.2)

Aponte o SDK criando um `local.properties` na raiz do projeto (esse arquivo é
local e está no `.gitignore`):

```properties
sdk.dir=/caminho/para/o/android-sdk
```

Depois compile a versão release:

```bash
gradle assembleRelease
```

O APK sai em `app/build/outputs/apk/release/app-release.apk`. Também dá para
abrir o projeto no Android Studio e compilar por lá.

> Observação: os ícones PNG antigos (`mipmap-*/ic_launcher.png`) não estão
> neste repositório; o ícone adaptativo vetorial em
> `app/src/main/res/mipmap-anydpi-v26/` está incluído. Em aparelhos com
> Android 7 (API 24–25) pode ser necessário gerar os PNGs a partir do vetor.

## Chave de assinatura (fica fora do repositório)

A chave que assina o APK **não** está neste repositório e nunca deve ser
versionada: nem o arquivo `.jks`, nem as senhas. O `.gitignore` já cobre
`*.jks`, `*.keystore` e `signing.properties`.

Isso é importante porque o Android só instala uma versão nova por cima da
anterior — mantendo login, favoritos, downloads e demais dados — se o APK for
assinado com **a mesma chave** e tiver o mesmo `applicationId`. Perder a chave
significa não conseguir mais atualizar o app mantendo os dados; assinar com
outra chave obriga a desinstalar e perder tudo.

O `app/build.gradle` procura a chave e as senhas **um nível acima da raiz do
projeto**:

```
< pasta pai >/
├── musiccloud-release.jks     ← chave de assinatura (fora do repositório)
├── signing.properties         ← senhas (fora do repositório)
└── music-cloud-player/        ← este repositório
    └── app/build.gradle
```

O `signing.properties` tem apenas três chaves (os valores ficam só na máquina
de quem compila):

```properties
storePassword=<senha do keystore>
keyAlias=<alias da chave>
keyPassword=<senha da chave>
```

Guarde uma cópia de segurança da chave e das senhas fora do computador de
build. Sem elas, não há como publicar atualização que instale por cima.
