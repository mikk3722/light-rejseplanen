# Rejser

Et uofficielt tool til Light Phone III, der finder rejser og afgange i Danmark.

- Åbner på dine gemte og seneste rejser og stoppesteder, med ét tryk til næste afgang
- Søg en rejse mellem stop eller adresser, nu eller med valgt dato og tid for afgang eller ankomst
- Se forsinkelser, spor og aflysninger, når de er meldt ind
- Gem en rejse eller et stop med dit eget navn, f.eks. "Arbejde", og vend rejsen med ét tryk
- Se afgange fra et stop
- Tryk på et tog eller en bus og se alle stop med tider, spor og forsinkelser

Version 0.1.0 er prøvet på en Light Phone III.

## Data

Toolet spørger [Transitous](https://transitous.org), en åben rejseplanlægger drevet af frivillige.
De bruger Rejseplans egne køreplaner (GTFS) og realtidsdata (SIRI). Der skal ikke bruges en nøgle.
Se [datakilderne](https://transitous.org/sources) og
[reglerne for brug](https://transitous.org/api/): ikke-kommercielt, åben kildekode, og højst
omkring 720 rejsesøgninger i døgnet uden aftale. Derfor henter toolet kun noget, når du beder om det.

## Byg

Kræver JDK 17 eller nyere og Android SDK 36.

    ./gradlew :tool:testDebugUnitTest
    ./gradlew :tool:assembleDebug

Selve toolet ligger i `tool/`. Resten er [light-sdk](https://github.com/lightphone/light-sdk) 0.4.8
(MIT, se `LICENSE`), uden eksempler, byggeserver og dokumentation.

## Privatliv

Søgninger sendes til Transitous. Gemte rejser og seneste steder bliver på telefonen.
