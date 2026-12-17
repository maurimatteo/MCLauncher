# MCLauncher

Interfaccia desktop Java per gestire istanze Minecraft separate. La GUI usa **Swing e solo API standard del JDK**: nessuna libreria di terze parti, Python, Maven o Gradle.

## Avvio (Windows)

1. Installa un **JDK 21 o successivo** (serve `javac`, non basta il solo JRE) e assicurati che `java` e `javac` siano nel `PATH`.
2. Estrai il repository e avvia `Avvia-GUI.bat`.
3. Crea un'istanza, selezionala e premi **Installa NeoForge 1.21.1**. L'installer ufficiale NeoForge 21.1.268 viene scaricato dal repository Maven ufficiale se non è già presente in `downloads/`, quindi viene eseguito con il Java installato.
4. **Apri cartella** apre la directory dei file dell'istanza. Rimuovi elimina solo il profilo dall'elenco e non cancella i file.

La GUI compila `MCLauncherGUI.java` con `javac` nella directory locale `build/` e avvia la classe compilata. Non c'è una catena di build o una dipendenza Java esterna.

## Dati e compatibilità

- Elenco e configurazione delle istanze: `Minecraft/gui-instances/instances.properties`.
- File installati: `Minecraft/gui-instances/<istanza>/`.
- Installer NeoForge: `downloads/neoforge-21.1.268-installer.jar` (scaricabile anche dalla GUI dal server ufficiale).
- Il download e l'installazione richiedono connessione Internet. Il launcher testuale precedente (`mclauncher-tui.sh`) resta separato e usa Git Bash su Windows; la GUI Java non dipende da esso.

## Compilazione manuale

```bat
mkdir build
javac -encoding UTF-8 -d build MCLauncherGUI.java
java -cp build MCLauncherGUI .
```
