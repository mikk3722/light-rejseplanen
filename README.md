# Rejseplan

*An unofficial Light Phone III tool for public transport in Denmark, in Danish and English. Not affiliated
with Rejsekort & Rejseplan A/S. Searches are sent to [Transitous](https://transitous.org), see
[PRIVACY.md](PRIVACY.md).*

Et uofficielt tool til Light Phone III, der finder rejser og afgange i Danmark.

- Åbner på dine favoritter og seneste rejser og stoppesteder, med ét tryk til næste afgang
- Søg en rejse mellem stop eller adresser, nu eller med valgt dato og tid for afgang eller ankomst
- Se forsinkelser, spor og aflysninger, når de er meldt ind
- Tryk på stjernen for at gøre en rejse eller et stop til favorit, og giv den dit eget navn, f.eks. "Arbejde"
- Søg fra din placering, hvis du giver lov
- Vend rejsen med ét tryk
- Se afgange fra et stop
- Tryk på et tog, en metro eller en bus og se alle stop med tider, spor og forsinkelser
- Dansk eller engelsk, som vælges under Indstillinger

Version 0.2.0 er prøvet på en Light Phone III.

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

Søgninger sendes til Transitous, også din placering, når du vælger "Min placering".
Favoritter og seneste steder bliver på telefonen.
Se [PRIVACY.md](PRIVACY.md).
