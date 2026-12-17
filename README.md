# MCLauncher

Interfaccia desktop Java per gestire istanze Minecraft separate. La GUI usa **Swing e solo API standard del JDK**: nessuna libreria Java di terze parti, Maven o Gradle. NeoForge viene installato con il suo installer ufficiale, scaricato quando serve.

## Usare il JAR di una release

1. Apri la sezione [Releases](../../releases) e scarica `MCLauncher.jar`.
2. Installa Java 21 o successivo.
3. Avvia il file con doppio clic, se il sistema associa i JAR a Java, oppure da terminale:

   ```bash
   java -jar MCLauncher.jar
   ```

La GUI crea i dati sotto `~/.mclauncher/` (su Windows: la home dell'utente, ad esempio `C:\Users\<utente>\.mclauncher`). Non servono i sorgenti del repository per usare il JAR. L'installer NeoForge e gli altri file di gioco vengono scaricati dai servizi ufficiali al momento dell'installazione.

## Creare una release

La GitHub Action in `.github/workflows/release.yml` compila `MCLauncherGUI.java` con JDK 21, crea `MCLauncher.jar` con manifest eseguibile e lo allega alla release. Per pubblicarne una nuova, assegna e invia un tag `v*`:

```bash
git tag v1.0.0
git push origin v1.0.0
```

Il workflow pubblica la release GitHub con **un solo JAR applicativo** come asset. L'avvio manuale del workflow da Actions compila lo stesso JAR e lo rende scaricabile come artifact, senza creare una release.

## Sviluppo dal repository (Windows)

1. Installa un **JDK 21 o successivo** (`java` e `javac` nel `PATH`).
2. Avvia `Avvia-GUI.bat`: compila il sorgente nella cartella locale `build/` e avvia la GUI.
3. Crea un'istanza, selezionala e premi **Installa NeoForge 1.21.1**. L'installer ufficiale NeoForge 21.1.268 viene scaricato dal Maven ufficiale se non è già presente e viene eseguito con Java.
4. **Apri cartella** apre la directory dell'istanza. **Rimuovi** elimina solo il profilo dall'elenco, non i file.

## Dati e compatibilità

- Da sorgente: istanze in `Minecraft/gui-instances/` e installer in `downloads/`.
- Dal JAR pubblicato: istanze e installer sotto `~/.mclauncher/` nella cartella home dell'utente.
- Il download/installazione NeoForge richiede Internet.
- Il launcher testuale esistente (`mclauncher-tui.sh`) resta separato; la GUI Java non dipende da Git Bash.

## Compilazione manuale

```bash
mkdir -p build
javac -encoding UTF-8 --release 21 -d build MCLauncherGUI.java
jar --create --file build/MCLauncher.jar --main-class MCLauncherGUI -C build .
java -jar build/MCLauncher.jar
```
