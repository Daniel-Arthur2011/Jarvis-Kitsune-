# JARVIS — IRON KITSUNE MARK I

Assistente Android nativo desenvolvido em **Kotlin + Jetpack Compose**, otimizado para **Android 14** e aparelhos modestos (como o Moto G04 com 4 GB de RAM).

## Configuração Segura do Gemini (Sem API Key no Código-Fonte)

Este projeto utiliza o **Firebase AI Logic (`Firebase.ai`)** com **Firebase App Check**. Nenhuma chave de API (`GEMINI_API_KEY`) precisa ser colocada no código-fonte.

1. O aplicativo já está vinculado ao projeto Firebase provisionado via `app/google-services.json` e `app/src/main/res/values/firebase_applet_config.xml`.
2. Em modo **Debug**, o App Check usa o token de depuração fornecido via `Intent` (`FIREBASE_APPCHECK_DEBUG_TOKEN`), persistido de forma síncrona antes da inicialização do provider.
3. Em modo **Release**, o App Check utiliza **reCAPTCHA Enterprise** com a chave definida em `recaptcha_site_key`.
4. Ao exportar ou publicar em um repositório Git público, **não versione** chaves privadas nem o arquivo `app/google-services.json` do seu ambiente de produção sem revisar as regras de segurança do seu projeto Firebase.

## Permissões Android

- `INTERNET`: Comunicação segura com o Gemini via Firebase AI Logic.
- `RECORD_AUDIO`: Solicitada **somente em tempo de execução** quando o usuário toca em **Iniciar Conversa** ou no botão de **Microfone**.

## Arquitetura Modular

- **Ativos (reais):**
  - Histórico local de conversas (Room Database)
  - Memória de Projetos (Room Database, enviada como contexto real ao Gemini)
  - Comandos Personalizados (Room Database, executáveis na tela principal)
  - Controle de Aplicativos Android (Intents oficiais do sistema)
  - Voz PT-BR (`TextToSpeech` com seleção de vozes reais, preferência grave, controle de tom/velocidade/volume e interrupção imediata)
  - Reconhecimento de voz (`SpeechRecognizer` PT-BR)
- **Preparados para hardware futuro (sem simulação):**
  - `BluetoothTransportContract` (Integração Bluetooth)
  - `SmartwatchBridgeContract` (Smartwatch HryFine)
  - `PhysicalReactorContract` (Reator físico IRON KITSUNE)

## Compilação Local

```bash
./gradlew assembleDebug
```
