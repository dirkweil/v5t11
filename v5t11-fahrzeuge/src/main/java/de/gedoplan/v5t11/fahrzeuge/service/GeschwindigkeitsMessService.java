package de.gedoplan.v5t11.fahrzeuge.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.TreeMap;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.jboss.logging.Logger;

import de.gedoplan.v5t11.fahrzeuge.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeug;
import de.gedoplan.v5t11.fahrzeuge.gateway.StatusGateway;
import de.gedoplan.v5t11.fahrzeuge.persistence.FahrzeugRepository;
import de.gedoplan.v5t11.util.cdi.Changed;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.ObservesAsync;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import lombok.AllArgsConstructor;
import lombok.Getter;

@ApplicationScoped
public class GeschwindigkeitsMessService {

  // Minimale Fahrzeit; darunter keine valide Messung
  private static final long MIN_T = 500L;

  @Inject
  ParcoursService parcoursService;

  @Inject
  ConfigService configService;

  @Inject
  @RestClient
  StatusGateway statusGateway;

  @Inject
  FahrzeugRepository fahrzeugRepository;

  @Inject
  Logger logger;

  @AllArgsConstructor
  private static enum Status {
    START("Messung beginnt für %s"),
    VON_LINKS_VOR("Fahrzeug fährt mit %s von links auf Messgleis zu"),
    VON_RECHTS_VOR("Fahrzeug fährt mit %s von rechts auf Messgleis zu"),
    VON_LINKS_AUF("Fahrzeug fährt mit %s auf Messgleis nach rechts"),
    VON_RECHTS_AUF("Fahrzeug fährt mit %s auf Messgleis nach links"),
    AUSLAUF("Fahrzeug fährt mit %s zum Umkehrgleis"),
    BEENDET("Messung beendet"),
    FEHLER("Messung fehlgeschlagen (s. Server-Log)");

    @Getter
    private String description;
  }

  private Fahrzeug fahrzeug;

  @Getter
  private Gleis linkesUmkehrGleis;
  @Getter
  private Gleis linkesAnschlussGleis;
  @Getter
  private Gleis messGleis;
  @Getter
  private Gleis rechtesAnschlussGleis;
  @Getter
  private Gleis rechtesUmkehrGleis;

  private Status status;

  @Getter
  private String statusDescription;

  private Runnable observer;

  private List<Integer> messPlan;

  private int planFahrstufe;
  private int fahrstufe;
  private boolean rueckwaerts;
  private String fahrstufenBeschreibung;

  private long startMillis;

  @Getter
  private Map<Integer, Long> geschwindigkeit = new TreeMap<>();

  private boolean profilMessung;

  @PostConstruct
  void init() {
    String[] strecke = this.configService.getFahrzeugeMessungStrecke().orElse(null);
    if (strecke == null || strecke.length != 5) {
      this.logger.warnf("Property %s muss 5 Gleis-Ids enthalten; Geschwindigkeitsmessung nicht möglich", ConfigService.PROPERTY_FAHRZEUGE_MESSUNG_STRECKE);
      return;
    }

    Gleis[] gleise = new Gleis[5];
    for (int i = 0; i < gleise.length; i++) {
      String id = strecke[i].trim();
      gleise[i] = this.parcoursService.findGleisById(BereichselementId.fromString(id)).orElse(null);
      if (gleise[i] == null) {
        this.logger.warnf("Gleis %s aus Property %s nicht gefunden; Geschwindigkeitsmessung nicht möglich", id, ConfigService.PROPERTY_FAHRZEUGE_MESSUNG_STRECKE);
        return;
      }
    }

    this.linkesUmkehrGleis = gleise[0];
    this.linkesAnschlussGleis = gleise[1];
    this.messGleis = gleise[2];
    this.rechtesAnschlussGleis = gleise[3];
    this.rechtesUmkehrGleis = gleise[4];
  }

  public void attachObserver(Runnable observer) {
    // TODO mehrere Observer? ggf. ausschliessen?
    this.observer = observer;
    this.logger.debug("View attached");
  }

  public void detachObserver() {
    this.observer = null;
    this.logger.debug("View detached");
  }

  public void startHoechstgeschwindigkeitsMessung(Fahrzeug fahrzeug) {

    this.fahrzeug = this.fahrzeugRepository.findById(fahrzeug.getId()).get();
    if (!this.fahrzeug.hatDecoder()) {
      throw new IllegalStateException("Fahrzeug " + this.fahrzeug.getBetriebsnummer() + " hat keinen Decoder");
    }

    int maxFahrstufe = this.fahrzeug.getFahrzeugdecoder().getDecoderAdr().getSystemTyp().getMaxFahrstufe();
    int faktor = this.fahrzeug.getFahrzeugdecoder().isRueckwaerts() ? -1 : 1;
    this.logger.debugf("maxFahrstufe=%d, faktor=%d", maxFahrstufe, faktor);
    this.messPlan = new ArrayList<>();
    this.messPlan.add(maxFahrstufe * faktor);
    this.messPlan.add(-maxFahrstufe * faktor);

    this.profilMessung = false;

    this.geschwindigkeit.clear();

    if (isSimulation()) {
      this.geschwindigkeit.put(maxFahrstufe, this.v100_v.get(maxFahrstufe));
      this.geschwindigkeit.put(-maxFahrstufe, this.v100_v.get(-maxFahrstufe));
      changeStatus(Status.BEENDET);
    } else {
      start("Höchstgeschwindigkeitsmessung");
    }
  }

  public void startProfilMessung(Fahrzeug fahrzeug) {

    this.fahrzeug = this.fahrzeugRepository.findById(fahrzeug.getId()).get();
    if (!this.fahrzeug.hatDecoder()) {
      throw new IllegalStateException("Fahrzeug " + this.fahrzeug.getBetriebsnummer() + " hat keinen Decoder");
    }

    int maxFahrstufe = this.fahrzeug.getFahrzeugdecoder().getDecoderAdr().getSystemTyp().getMaxFahrstufe();
    int schrittweite = Math.max(5, maxFahrstufe / 12);
    int limit = (maxFahrstufe + schrittweite - 1) / schrittweite * schrittweite;
    int faktor = this.fahrzeug.getFahrzeugdecoder().isRueckwaerts() ? -1 : 1;
    this.logger.debugf("maxFahrstufe=%d, schrittweite=%d, limit=%d, faktor=%d", maxFahrstufe, schrittweite, limit,
        faktor);
    this.messPlan = new ArrayList<>();
    for (int i = 0; i <= limit; i += schrittweite) {
      int low = Math.min(Math.max(i, 1), maxFahrstufe);
      this.messPlan.add(low * faktor);

      int high = Math.min(Math.max(limit - i, 1), maxFahrstufe);
      this.messPlan.add(-high * faktor);
    }

    this.profilMessung = true;

    this.geschwindigkeit.clear();
    this.geschwindigkeit.put(0, 0L);

    if (isSimulation()) {
      this.geschwindigkeit.putAll(this.v100_v);
      changeStatus(Status.BEENDET);
    } else {
      start("Geschwindigkeitsprofilmessung");
    }

  }

  private void start(String name) {
    if (this.messGleis == null) {
      this.logger.errorf("%s nicht möglich: Messstrecke nicht korrekt konfiguriert (Property %s)", name, ConfigService.PROPERTY_FAHRZEUGE_MESSUNG_STRECKE);
      this.statusDescription = "Messstrecke nicht korrekt konfiguriert";
      if (this.observer != null) {
        this.observer.run();
      }
      return;
    }

    if (isAktiv()) {
      this.logger.errorf("Mess-Service ist bereits im Status %s", this.status.name());
      return;
    }

    Integer messGleisLaenge = this.messGleis.getLaenge();
    if (messGleisLaenge == null || messGleisLaenge <= 0) {
      this.logger.errorf("%s nicht möglich: Messgleis %s hat keine Länge > 0", name, this.messGleis.getId());
      this.statusDescription = "Messgleis hat keine Länge";
      if (this.observer != null) {
        this.observer.run();
      }
      return;
    }

    this.logger.debugf("%s für %s auf %s-%s-%s-%s-%s",
        name,
        fahrzeug.getBetriebsnummer(),
        linkesUmkehrGleis.getId(),
        linkesAnschlussGleis.getId(),
        messGleis.getId(),
        rechtesAnschlussGleis.getId(),
        rechtesUmkehrGleis.getId());

    this.logger.debugf("Messplan: %s", messPlan);
    if (messPlan.isEmpty()) {
      this.statusDescription = "Messplan ist leer";
      if (this.observer != null) {
        this.observer.run();
      }
      return;
    }

    start();
  }

  private void start() {
    this.planFahrstufe = this.messPlan.remove(0);
    steuereFahrzeug();
    changeStatus(Status.START);
  }

  public boolean isAktiv() {
    return this.status != null && this.status != Status.BEENDET;
  }

  public void abbrechen() {
    if (isAktiv()) {
      this.logger.debug("Messung abbrechen");

      this.planFahrstufe = 0;
      steuereFahrzeug();
      changeStatus(Status.BEENDET);
    }
  }

  private void steuereFahrzeug() {
    this.fahrstufe = Math.abs(planFahrstufe);
    if (this.fahrstufe != 0) {
      this.rueckwaerts = planFahrstufe < 0;
    }
    this.fahrstufenBeschreibung = String.format("Fahrstufe %d %s", this.fahrstufe, this.rueckwaerts ? "rückwärts" : "vorwärts");
    this.logger.debug(this.fahrstufenBeschreibung);
    try {
      this.statusGateway.changeFahrzeugdecoder(
          this.fahrzeug.getFahrzeugdecoder().getDecoderAdr(),
          true,
          this.fahrstufe,
          0,
          true,
          this.rueckwaerts);
    } catch (Exception e) {
      this.logger.error("Kann Fahrzeug nicht steuern", e);
      changeStatus(Status.BEENDET);
    }
  }

  void gleisChanged(@ObservesAsync @Changed Gleis gleis) {
    if (this.logger.isDebugEnabled()) {
      if (gleis.equals(this.linkesUmkehrGleis)
          || gleis.equals(this.linkesAnschlussGleis)
          || gleis.equals(this.messGleis)
          || gleis.equals(this.rechtesAnschlussGleis)
          || gleis.equals(this.rechtesUmkehrGleis)) {
        this.logger.debugf("Gleis %s: %s", gleis.getId(), gleis.isBesetzt() ? "frei -> besetzt" : "besetzt -> frei");
      }
    }
    if (gleis.isBesetzt()) {
      switch (this.status) {
      case START -> {
        if (gleis.equals(this.linkesAnschlussGleis)) {
          this.logger.debugf("Fahrzeug hat linkes Anschlussgleis %s erreicht", gleis.getId());
          changeStatus(Status.VON_LINKS_VOR);
        } else if (gleis.equals(this.rechtesAnschlussGleis)) {
          this.logger.debugf("Fahrzeug hat rechtes Anschlussgleis %s erreicht", gleis.getId());
          changeStatus(Status.VON_RECHTS_VOR);
        }
      }
      case VON_LINKS_VOR -> {
        if (gleis.equals(this.messGleis)) {
          startStopWatch(gleis);
          this.logger.debugf("Fahrzeug hat Messgleis %s erreicht", gleis.getId());
          changeStatus(Status.VON_LINKS_AUF);
        }
      }
      case VON_RECHTS_VOR -> {
        if (gleis.equals(this.messGleis)) {
          startStopWatch(gleis);
          this.logger.debugf("Fahrzeug hat Messgleis %s erreicht", gleis.getId());
          changeStatus(Status.VON_RECHTS_AUF);
        }
      }
      case VON_LINKS_AUF -> {
        if (gleis.equals(this.rechtesAnschlussGleis)) {
          stopStopWatch(gleis);
          this.logger.debugf("Fahrzeug hat rechtes Anschlussgleis %s erreicht", gleis.getId());
          auslauf();
        } else if (gleis.equals(this.rechtesUmkehrGleis)) {
          this.logger.debugf("Fahrzeug hat rechtes Umkehrgleis %s vor dem rechten Anschlussgleis %s erreicht; keine valide Messung",
              gleis.getId(), this.rechtesAnschlussGleis.getId());
          changeStatus(Status.AUSLAUF);
          gleisChanged(gleis);
        }
      }
      case VON_RECHTS_AUF -> {
        if (gleis.equals(this.linkesAnschlussGleis)) {
          stopStopWatch(gleis);
          this.logger.debugf("Fahrzeug hat linkes Anschlussgleis %s erreicht", gleis.getId());
          auslauf();
        } else if (gleis.equals(this.linkesUmkehrGleis)) {
          this.logger.debugf("Fahrzeug hat linkes Umkehrgleis %s vor dem linken Anschlussgleis %s erreicht; keine valide Messung",
              gleis.getId(), this.linkesAnschlussGleis.getId());
          changeStatus(Status.AUSLAUF);
          gleisChanged(gleis);
        }
      }
      case AUSLAUF -> {
        if (gleis.equals(this.linkesUmkehrGleis) || gleis.equals(this.rechtesUmkehrGleis)) {
          this.logger.debugf("Fahrzeug hat Umkehrgleis %s erreicht", gleis.getId());
          stop();
          if (!this.messPlan.isEmpty()) {
            try {
              Thread.sleep(5000);
            } catch (InterruptedException e) {
              // ignore
            }
            start();
          }
        }
      }
      case null, default -> {
      }
      }
    }
  }

  private void auslauf() {
    this.planFahrstufe = this.fahrzeug.getFahrzeugdecoder().getDecoderAdr().getSystemTyp().getMaxFahrstufe();
    if (this.rueckwaerts) {
      this.planFahrstufe = -this.planFahrstufe;
    }
    steuereFahrzeug();
    changeStatus(Status.AUSLAUF);
  }

  private void stop() {
    this.planFahrstufe = 0;
    steuereFahrzeug();
    changeStatus(Status.BEENDET);
  }

  private void changeStatus(Status status) {
    this.status = status;
    this.statusDescription = String.format(Locale.GERMAN, status.description, this.fahrstufenBeschreibung);
    if (this.observer != null) {
      this.observer.run();
    }
  }

  private void startStopWatch(Gleis gleis) {
    this.startMillis = gleis.getLastChangeMillis();
  }

  private void stopStopWatch(Gleis gleis) {
    long stopMillis = gleis.getLastChangeMillis();
    long messMillis = stopMillis - this.startMillis;

    if (messMillis < MIN_T) {
      logger.warnf("Gleis %s in %d ms durchfahren; keine valide Messung", this.messGleis.getId(), messMillis);
    } else {

      // Modellgeschwindigkeit in µm/s
      long modellGeschwindigkeit = this.messGleis.getLaenge() * 1000L * 1000L / messMillis;

      // Realgeschwindigkeit in km/h
      long realGeschwindigkeit = convertModellZuRealGeschwindigkeit(modellGeschwindigkeit);

      this.logger.debugf("Zeit: %,d ms, Geschwindigkeit: %,d µm/s ≙ %f km/h", messMillis, modellGeschwindigkeit, realGeschwindigkeit);

      this.geschwindigkeit.put(this.planFahrstufe, modellGeschwindigkeit);
    }

    if (this.observer != null) {
      this.observer.run();
    }
  }

  // TODO Magic number
  long anlagenMassstab = 160;

  public long convertModellZuRealGeschwindigkeit(long modellMicromProS) {
    long sProH = 60L * 60L;
    long micromProKm = 1000L * 1000L * 1000L;
    return modellMicromProS * anlagenMassstab * sProH / micromProKm;
  }

  @Transactional
  public void save() {
    this.fahrzeug = this.fahrzeugRepository.findById(this.fahrzeug.getId()).get();

    if (!this.profilMessung) {
      saveHoechstgeschwindigkeit();
    } else {
      saveGeschwindigkeitsprofil();
    }
  }

  private void saveHoechstgeschwindigkeit() {
    this.fahrzeug.getGeschwindigkeit().putAll(this.geschwindigkeit);
  }

  private void saveGeschwindigkeitsprofil() {
    this.fahrzeug.getGeschwindigkeit().clear();
    this.fahrzeug.getGeschwindigkeit().putAll(this.geschwindigkeit);

    Entry<Integer, Long> low = null;
    for (Entry<Integer, Long> high : this.geschwindigkeit.entrySet()) {
      if (low != null) {
        int fsLow = low.getKey();
        int fsHigh = high.getKey();
        int fsDiff = fsHigh - fsLow;
        long vLow = low.getValue();
        long vHigh = high.getValue();
        long vDiff = vHigh - vLow;
        this.logger.debugf("Interpolation: %d/%d -> %d,%d", fsLow, vLow, fsHigh, vHigh);
        for (int fs = fsLow + 1; fs < fsHigh; ++fs) {
          long v = vLow + vDiff * (fs - fsLow) / fsDiff;
          this.logger.debugf("  %d/%d", fs, v);
          this.fahrzeug.getGeschwindigkeit().put(fs, v);
        }
      }

      low = high;

    }
  }

  @ConfigProperty(name = "v5t11.host")
  String v5t11Host;

  private boolean isSimulation() {
    return !("mbahn".equals(this.v5t11Host));
  }

  private final Map<Integer, Long> v100_v = Map.ofEntries(
      Map.entry(-1, 3216L),
      Map.entry(-10, 7191L),
      Map.entry(-20, 13060L),
      Map.entry(-30, 18673L),
      Map.entry(-40, 25719L),
      Map.entry(-50, 32057L),
      Map.entry(-60, 50765L),
      Map.entry(-70, 56105L),
      Map.entry(-80, 65196L),
      Map.entry(-90, 74289L),
      Map.entry(-100, 101147L),
      Map.entry(-110, 115482L),
      Map.entry(-120, 146806L),
      Map.entry(-127, 182817L),
      Map.entry(1, 3057L),
      Map.entry(10, 7087L),
      Map.entry(20, 12857L),
      Map.entry(30, 18308L),
      Map.entry(40, 25198L),
      Map.entry(50, 31396L),
      Map.entry(60, 49539L),
      Map.entry(70, 55000L),
      Map.entry(80, 64065L),
      Map.entry(90, 73115L),
      Map.entry(100, 100018L),
      Map.entry(110, 113820L),
      Map.entry(120, 143893L),
      Map.entry(127, 160076L));

  public void removeMessung(int fahrstufe) {
    this.logger.debugf("Messung für Fahrstufe %d entfernen", fahrstufe);
    this.geschwindigkeit.remove(fahrstufe);
  }

}
