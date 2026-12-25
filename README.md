# Rejser

Et uofficielt tool til Light Phone III, der finder rejser og afgange med Rejseplans API 2.0.

- Søg en rejse mellem stop eller adresser, nu eller på et bestemt tidspunkt
- Se forsinkelser, spor og aflysninger
- Gem faste rejser
- Se afgange fra et stop

Toolet er ikke bygget eller afprøvet på en telefon endnu.

## Nøgle

Du skal bruge din egen nøgle (`accessId`) fra
[Rejseplan Labs](https://labs.rejseplan.dk/hc/da/articles/21554723926557-Om-API-2-0).
Den er gratis til ikke-kommerciel brug, op til 50.000 kald om måneden. Nøglen indtastes i toolet
og gemmes kun på telefonen. Læg den aldrig i koden.

## Byg

Kræver JDK 17 eller nyere og Android SDK 36.

    ./gradlew :tool:testDebugUnitTest
    ./gradlew :tool:assembleDebug

Selve toolet ligger i `tool/`. Resten er [light-sdk](https://github.com/lightphone/light-sdk) 0.4.8
(MIT, se `LICENSE`), uden eksempler, byggeserver og dokumentation.

## Privatliv

Søgninger og nøglen sendes kun til Rejseplan. Gemte rejser og seneste steder bliver på telefonen.
Data: Rejseplan, CC BY 4.0.
