# MCLauncher

Interfaccia desktop Java per gestire istanze Minecraft separate. La GUI usa **Swing e solo API standard del JDK**: nessuna libreria Java di terze parti, Maven o Gradle. Il JAR della release include l'installer ufficiale NeoForge; durante l'installazione scarica i componenti Minecraft dai servizi ufficiali e il modpack Superb Warfare Expanded da Modrinth.

## Usare il JAR di una release

1. Apri la sezione [Releases](../../releases) e scarica `MCLauncher.jar`.
2. Installa Java 21 (versione usata per compilare e verificare l'installer; Java 26, presente nel log segnalato, non è stata testata con Minecraft 1.21.1).
3. Avvia il file con doppio clic, se il sistema associa i JAR a Java, oppure da terminale:

   ```bash
   java -jar MCLauncher.jar
   ```

La GUI crea i dati sotto `~/.mclauncher/` (su Windows: la home dell'utente, ad esempio `C:\Users\<utente>\.mclauncher`). Non servono i sorgenti del repository per usare il JAR. Premi **Installa NeoForge + Superb Warfare**: l'app installa NeoForge 21.1.234 e recupera tramite API Modrinth la versione compatibile più recente del modpack Superb Warfare Expanded per Minecraft 1.21.1 / NeoForge, con addon e dipendenze. La versione Modrinth può essere una beta; l'app lo segnala prima di iniziare.

Il JAR non contiene il client o gli asset Minecraft, né i file binari proprietari delle mod: le loro licenze non autorizzano automaticamente la redistribuzione nel fork/release. Vengono scaricati al momento dell'installazione direttamente dai servizi ufficiali di Minecraft e Modrinth nella cartella dell'istanza. Per questo la prima installazione richiede Internet e spazio disco aggiuntivo. Per avviare il gioco serve un account Minecraft valido nel launcher ufficiale.

## Creare una release

La GitHub Action in `.github/workflows/release.yml` compila `MCLauncherGUI.java` con JDK 21, include nel singolo `MCLauncher.jar` l'installer ufficiale NeoForge 21.1.234 e lo allega alla release. Non incorpora i file Minecraft o le mod. Per pubblicarne una nuova, assegna e invia un tag `v*`:

```bash
git tag v1.0.0
git push origin v1.0.0
```

Il workflow pubblica la release GitHub con **un solo JAR applicativo** come asset. L'avvio manuale del workflow da Actions compila lo stesso JAR e lo rende scaricabile come artifact, senza creare una release.

## Sviluppo dal repository (Windows)

1. Installa il **JDK 21** (`java` e `javac` nel `PATH`).
2. Avvia `Avvia-GUI.bat`: compila il sorgente nella cartella locale `build/` e avvia la GUI.
3. Crea un'istanza, selezionala e premi **Installa NeoForge + Superb Warfare**. NeoForge 21.1.234 e il modpack/addon vengono installati nell'istanza; Internet è necessario.
4. **Apri cartella** apre la directory dell'istanza. **Rimuovi** elimina solo il profilo dall'elenco, non i file.

## Dati e compatibilità

- Da sorgente: istanze in `Minecraft/gui-instances/` e installer in `downloads/`.
- Dal JAR pubblicato: istanze e installer sotto `~/.mclauncher/` nella cartella home dell'utente.
- La prima installazione richiede Internet: il gioco e le mod non sono incorporati nel JAR per motivi di licenza/redistribuzione.
- Il launcher testuale esistente (`mclauncher-tui.sh`) resta separato; la GUI Java non dipende da Git Bash.

## Compilazione manuale

```bash
mkdir -p build
javac -encoding UTF-8 --release 21 -d build MCLauncherGUI.java
jar --create --file build/MCLauncher.jar --main-class MCLauncherGUI -C build .
java -jar build/MCLauncher.jar
```
