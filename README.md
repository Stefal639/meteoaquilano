# Meteo AQuilano – App Android

App ufficiale di **[www.meteoaquilano.it](https://www.meteoaquilano.it)** per Android
(Kotlin, minSdk 24 / Android 7.0, targetSdk 36), con pubblicità **Google AdMob**.

È un'app **ibrida**: le parti del sito che funzionano già bene su mobile (Home,
Previsioni, dettaglio stazione, mappa) sono mostrate in una WebView ottimizzata.
Le parti che su telefono funzionano male, o che con codice nativo rendono di più,
sono **native**.

| Sezione | Tipo | Cosa fa |
|---|---|---|
| **Home** | Web ottimizzato | Home del sito senza menu e footer duplicati e con margini compatti |
| **Stazioni** | **Nativa** | Schede leggibili al posto della tabella a 10 colonne. Ricerca, filtro "solo online", **preferite in cima**, aggiornamento ogni 5 min, cache offline |
| **Previsioni** | Web ottimizzato | Pagina previsioni del sito (mappa Leaflet compresa) |
| **Radar** | **Nativa** | Radar, satellite (GIF animate) e carte sinottiche, con zoom a schermo intero e aggiornamento automatico |
| **Webcam** | **Nativa** | Galleria a griglia di oltre 40 webcam, con ricerca e zoom |
| **Mappa** | **Nativa** | Pulsante mappa nelle schede Stazioni e Webcam. Selettore "Stazioni meteo / Webcam", stazioni come palline colorate con la temperatura (scala da blu scuro a -30 °C a rosso scuro a +40 °C, con legenda), popup con min/max/raffica e "Apri stazione", webcam con anteprima |
| Dettaglio stazione, Mappa, Chi siamo, Area riservata | Web | Si aprono in una schermata dedicata con "indietro", condividi e "apri nel browser" |
| **Widget Home** | **Nativo** | Temperatura, minime/massime, pioggia e raffica di una stazione scelta dall'utente |

Altre caratteristiche:
- splash screen e icona con il logo dell'associazione, colori del sito;
- tira-per-aggiornare (disattivato automaticamente quando si trascina una mappa o un grafico);
- link esterni (Facebook, Instagram, siti terzi) aperti nelle Custom Tabs, email con l'app di posta;
- pagina di errore offline con "Riprova" e cache delle pagine già viste;
- **App Links**: i link a meteoaquilano.it (WhatsApp, Facebook…) si aprono direttamente nell'app;
- tasto Indietro coerente: cronologia della pagina → scheda Home → uscita.

## Pubblicità (AdMob)

- **Banner adattivo** fisso in basso su ogni schermata.
- **Interstitial** solo nei "punti di pausa" (apertura di un dettaglio o di un'immagine a schermo intero):
  al massimo 1 ogni 4 aperture, almeno 3 minuti tra uno e l'altro, mai nei primi 2 minuti d'uso.
  I parametri sono in `app/src/main/java/it/meteoaquilano/app/ads/AdsManager.kt`.
- **Consenso GDPR** con Google UMP, obbligatorio in UE. Il modulo compare al primo avvio
  e l'utente può modificarlo dal menu, voce "Privacy e annunci".
- Le build di **debug usano sempre gli ID di test** di Google, così non rischi il ban
  dell'account per click non validi.

## Compilare l'app

### Senza installare nulla (GitHub Actions)
A ogni push GitHub compila l'app ed esegue i test (`.github/workflows/android.yml`).
In **Actions → ultima esecuzione → Artifacts** trovi `meteoaquilano-debug-apk`:
scaricalo e installalo sul telefono (bisogna consentire "origini sconosciute").

### Con Android Studio
Apri la cartella del progetto e premi ▶︎ Run. In alternativa, da terminale:

```bash
./gradlew assembleDebug
```

```bash
./gradlew testDebugUnitTest
```

## Pubblicare sul Play Store: checklist

1. **Account Google Play Console**: 25 $ una tantum.
   Conviene intestarlo all'associazione (account "Organizzazione").
2. **AdMob** (admob.google.com): crea l'app Android e due unità pubblicitarie,
   *Banner* e *Interstitial*. Inserisci i 3 ID in `gradle.properties`
   (`ADMOB_APP_ID`, `ADMOB_BANNER_ID`, `ADMOB_INTERSTITIAL_ID`) oppure nei Secrets di GitHub.
   In AdMob → *Privacy e messaggi* crea il **messaggio GDPR** (serve a UMP).
3. **File da pubblicare sul sito** (cartella `docs/site-files/`):
   - `app-ads.txt` nella root del sito: https://www.meteoaquilano.it/app-ads.txt
     (inserisci il tuo publisher ID; senza questo file AdMob limita gli annunci);
   - `.well-known/assetlinks.json` con l'impronta SHA-256 della chiave di firma,
     che trovi in Play Console → *Integrità app*. Serve per gli App Links.
4. **Privacy policy**: pubblica sul sito il testo di `docs/privacy-policy.md`
   (va fatto verificare) e inserisci il link nella scheda dello Store.
5. **Chiave di firma**: genera una sola volta il keystore e **conservalo con cura**.
   Se lo perdi, non potrai più aggiornare l'app.

   ```bash
   keytool -genkey -v -keystore meteoaquilano-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias meteoaquilano
   ```

   Poi crea `keystore.properties` nella root del progetto. Il file è escluso da git.

   ```properties
   storeFile=meteoaquilano-release.jks
   storePassword=...
   keyAlias=meteoaquilano
   keyPassword=...
   ```

   ```bash
   ./gradlew bundleRelease
   ```

   Il file da caricare è `app/build/outputs/bundle/release/app-release.aab`.
   Per farlo generare a GitHub aggiungi nei *Secrets* del repository: `MA_KEYSTORE_BASE64`
   (il .jks in base64), `MA_STOREPASSWORD`, `MA_KEYALIAS`, `MA_KEYPASSWORD`
   e i 3 ID AdMob.
6. **Scheda dello Store**: testi pronti in `docs/store-listing.md`. L'icona 512×512 è in `store/icon-512.png`.
7. Prima di aprire l'app al pubblico, pubblicala in **Test chiuso** con almeno
   12 tester per 14 giorni. Per i nuovi account sviluppatore personali è obbligatorio.

## Struttura del codice

```
app/src/main/
├── assets/inject/          CSS + JS iniettati nelle pagine del sito (riusabili su iOS)
├── java/it/meteoaquilano/app/
│   ├── MainActivity.kt     barra in basso, menu, banner, deep link
│   ├── Site.kt             URL del sito e smistamento dei link (Router)
│   ├── web/                WebView condivisa (WebContainer), schede web, pagina di dettaglio
│   ├── stations/           parser HTML della pagina /stations, cache offline, preferite, lista nativa
│   ├── radar/              radar/satellite (RadarSources.kt = elenco mappe), visualizzatore con zoom
│   ├── webcam/             galleria webcam
│   ├── widget/             widget Home + aggiornamento periodico (WorkManager)
│   └── ads/AdsManager.kt   AdMob + consenso UMP
└── res/                    layout, icone, colori del sito, testi in italiano
```

### Mappa
La mappa (`assets/map/`) è una pagina Leaflet 1.9.4 inclusa nell'app, con le stesse mappe di base del sito
(TopPlusOpen del BKG). Coordinate e dati arrivano dai due array JSON che la pagina `/stations`
contiene per la sua mappa (`window.stations` e `window.webcams`), letti da `map/MapData.kt`.
Scala colori e dimensione delle palline sono all'inizio di `assets/map/map.js` e in `map.css`.

### Dipendenza dall'HTML del sito
Il sito non offre un'API, quindi stazioni e webcam vengono lette dalla pagina
`/stations` tramite le classi CSS della tabella: `table#stazioni`, `table#webcams`,
`.name`, `.temp-current`, `.temp-min`, `.temp-max`, `.rain`, `.wind-speed`,
`.wind-gust` e `data-status`. **Se modificate il template, mantenete queste classi.**
Il test `StationParserTest` verifica il parsing su un estratto reale della pagina.
Meglio ancora: un piccolo endpoint JSON (es. `/api/stations`) renderebbe l'app
più veloce e robusta, e basterebbe sostituire `StationParser`.

L'app aggiunge allo User-Agent il suffisso `MeteoAquilanoApp/<versione>`: il sito
può riconoscerla, per esempio per nascondere elementi o mostrare contenuti dedicati.

## Suggerimenti per il sito (migliorano anche l'app)
- **Attivare la compressione gzip/brotli su nginx**: oggi `/stations` pesa circa 220 KB non compressi.
- **Sostituire il CDN di Tailwind** (`cdn.tailwindcss.com`, pensato solo per lo sviluppo) con un CSS compilato:
  la prima visualizzazione di ogni pagina sarebbe molto più rapida.
- Verificare i termini d'uso di Meteociel e Meteocentre per l'uso delle loro immagini
  in un'app con pubblicità. Le fonti si cambiano in `radar/RadarSources.kt`.

## E l'iPhone?
La versione iOS potrà riusare la stessa impostazione: WKWebView con gli stessi
`assets/inject/app.css` e `app.js`, più schermate native in SwiftUI per stazioni,
radar e webcam. In alternativa si può valutare un passaggio a Kotlin Multiplatform
per condividere il parser e i modelli dati.
