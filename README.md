# BigEnderChest

Every ender chest opens as a **54-slot double chest** instead of 27.
Existing ender chest items are kept. No commands, no config - just install it.
## Build

Needs **JDK 25** and the Paper 26.2 server jar (or `paper-api` 26.2).

```
javac --release 25 -encoding UTF-8 -cp paper-26.2.jar;libraries/* -d build src/**/*.java
copy src\*.yml build\
jar --create --file BigEnderChest-1.0.0.jar -C build .
```

Or grab the ready jar from **Releases**, drop it in `plugins/` and restart.
Made for **Paper 26.2**.
