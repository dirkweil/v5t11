package de.gedoplan.v5t11.fahrzeuge.service;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.faulttolerance.Timeout;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.jboss.logging.Logger;

import de.gedoplan.v5t11.fahrzeuge.entity.fahrstrasse.Fahrstrasse;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrstrasse.Fahrstrassenelement;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrweg.Weiche;
import de.gedoplan.v5t11.fahrzeuge.gateway.ParcoursGateway;
import de.gedoplan.v5t11.fahrzeuge.persistence.FahrstrasseRepository;
import de.gedoplan.v5t11.fahrzeuge.persistence.GleisRepository;
import de.gedoplan.v5t11.fahrzeuge.persistence.WeicheRepository;
import de.gedoplan.v5t11.util.cdi.Changed;
import de.gedoplan.v5t11.util.cdi.EventFirer;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;
import de.gedoplan.v5t11.util.domain.attribute.FahrstrassenFilter;
import de.gedoplan.v5t11.util.domain.attribute.FahrstrassenelementTyp;
import de.gedoplan.v5t11.util.domain.entity.Fahrwegelement;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class ParcoursService {

  @Inject
  @RestClient
  ParcoursGateway parcoursGateway;

  @Inject
  FahrstrasseRepository fahrstrasseRepository;

  @Inject
  GleisRepository gleisRepository;

  @Inject
  WeicheRepository weicheRepository;

  @Inject
  EventFirer eventFirer;

  @Inject
  Logger logger;

  @Inject
  ParcoursService self;

  @ConfigProperty(name = "v5t11.parcours.retry-interval", defaultValue = "10S")
  Duration retryInterval;

  // Maps werden beim (ggf. wiederholten) Laden komplett ersetzt, nicht verändert, da parallel gelesen wird
  private volatile SortedMap<BereichselementId, Gleis> gleise = new TreeMap<>();
  private volatile SortedMap<BereichselementId, Weiche> weichen = new TreeMap<>();
  private volatile SortedMap<BereichselementId, Fahrstrasse> fahrstrassen = new TreeMap<>();

  // Bereiche, die in den Fahrstrassen des Parcours vorkommen
  private volatile Set<String> bereiche = Set.of();

  private ScheduledExecutorService retryExecutor;

  /**
   * Parcours laden; bei Fehlschlag parallel zum Betrieb periodisch wiederholen, bis es gelingt.
   */
  public void loadParcoursWithRetry() {
    if (!this.self.loadParcours(true)) {
      this.logger.warnf("Laden des Parcours wird alle %s wiederholt, bis es gelingt", this.retryInterval);
      this.retryExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "parcours-loader");
        thread.setDaemon(true);
        return thread;
      });
      scheduleRetry();
    }
  }

  private void scheduleRetry() {
    this.retryExecutor.schedule(() -> {
      boolean success = false;
      try {
        success = this.self.loadParcours(false);
      } catch (Exception e) {
        this.logger.warn("Wiederholtes Laden des Parcours fehlgeschlagen", e);
      }

      if (success) {
        this.logger.info("Parcours geladen");
        this.retryExecutor.shutdown();
      } else {
        scheduleRetry();
      }
    }, this.retryInterval.toMillis(), TimeUnit.MILLISECONDS);
  }

  @PreDestroy
  void shutdownRetryExecutor() {
    if (this.retryExecutor != null) {
      this.retryExecutor.shutdownNow();
    }
  }

  /**
   * Parcours laden.
   *
   * @param logStacktrace Stacktrace loggen, wenn das Laden fehlschlägt
   * @return {@code true}, wenn die Fahrstrassen erfolgreich geladen wurden
   */
  @Transactional
  public boolean loadParcours(boolean logStacktrace) {
    boolean success = false;
    try {
      Set<Fahrstrasse> tmpFs = fetchNonCombiFahrstrassen();

      tmpFs.forEach(this::removeUnusedElements);
      completeFahrstrassen(tmpFs);

      tmpFs.forEach(fs -> this.logger.debugf("Loaded %s: %s", fs.getKey(),
          fs.getElemente().stream().map(fe -> fe.getId() + "(" + fe.getTyp() + ")").toList()));

      tmpFs.forEach(Fahrstrasse::injectFields);

      tmpFs
          .stream()
          .flatMap(fs -> fs.getElemente().stream())
          .forEach(Fahrstrassenelement::associateFahrwegelement);

      tmpFs.forEach(this.fahrstrasseRepository::merge);

      // Alte, nicht mehr vorhandene Fahrstrassen entfernen
      Set<BereichselementId> neueIds = tmpFs.stream().map(Fahrstrasse::getId).collect(Collectors.toSet());
      this.fahrstrasseRepository.findAll().stream()
          .filter(fs -> !neueIds.contains(fs.getId()))
          .forEach(this.fahrstrasseRepository::remove);

      success = true;
    } catch (Exception e) {
      if (logStacktrace) {
        this.logger.warn("Laden des Parcours fehlgeschlagen", e);
      } else {
        this.logger.warnf("Laden des Parcours fehlgeschlagen: %s", e.toString());
      }
    }

    SortedMap<BereichselementId, Fahrstrasse> newFahrstrassen = new TreeMap<>();
    this.fahrstrasseRepository.findAll().forEach(fs -> newFahrstrassen.put(fs.getId(), fs));
    this.fahrstrassen = newFahrstrassen;

    // Bereiche aller Fahrstrassenelemente (Fahrstrassen können bereichsübergreifend sein)
    this.bereiche = newFahrstrassen.values().stream()
        .flatMap(fs -> fs.getElemente().stream())
        .map(fe -> fe.getId().getBereich())
        .collect(Collectors.toUnmodifiableSet());

    SortedMap<BereichselementId, Gleis> newGleise = new TreeMap<>();
    this.gleisRepository.findByBereich(this.bereiche).forEach(g -> newGleise.put(g.getId(), g));
    this.gleise = newGleise;

    SortedMap<BereichselementId, Weiche> newWeichen = new TreeMap<>();
    this.weicheRepository.findByBereich(this.bereiche).forEach(w -> newWeichen.put(w.getId(), w));
    this.weichen = newWeichen;

    return success;
  }

  private void completeFahrstrassen(Set<Fahrstrasse> fahrstrassen) {
    Set<Fahrstrasse> umkehrFahrstrassen = fahrstrassen.stream().map(Fahrstrasse::createUmkehrung)
        .collect(Collectors.toSet());
    fahrstrassen.addAll(umkehrFahrstrassen);
  }

  @Timeout(value = 5000)
  Set<Fahrstrasse> fetchNonCombiFahrstrassen() {
    return this.parcoursGateway.getFahrstrassen(FahrstrassenFilter.NON_COMBI);
  }

  private void removeUnusedElements(Fahrstrasse fahrstrasse) {
    fahrstrasse.getElemente().removeIf(fe -> fe.getTyp() == FahrstrassenelementTyp.SIGNAL || fe.isSchutz());
  }

  public Optional<Gleis> findGleisById(BereichselementId id) {
    return Optional.ofNullable(this.gleise.get(id));
  }

  @Transactional
  public void update(Gleis receivedObject) {
    Gleis gleis = this.gleise.get(receivedObject.getId());
    if (gleis == null) {
      // Parcours noch nicht geladen: Gleis aus der DB holen
      gleis = this.gleisRepository.findById(receivedObject.getId()).orElse(null);
    }
    if (gleis != null) {
      copyStatus(gleis, receivedObject);
      this.gleisRepository.merge(gleis);
    } else {
      this.logger.warnf("Gleis %s nicht gefunden", receivedObject.toString(true));
    }
  }

  @Transactional
  public void update(Weiche receivedObject) {
    Weiche weiche = this.weichen.get(receivedObject.getId());
    if (weiche == null) {
      // Parcours noch nicht geladen: Weiche aus der DB holen
      weiche = this.weicheRepository.findById(receivedObject.getId()).orElse(null);
    }
    if (weiche != null) {
      copyStatus(weiche, receivedObject);
      this.weicheRepository.merge(weiche);
    } else {
      this.logger.warnf("Weiche %s nicht gefunden", receivedObject.toString(true));
    }
  }

  private void copyStatus(Fahrwegelement to, Fahrwegelement from) {
    if (to != null && from.getLastChangeMillis() > to.getLastChangeMillis()) {
      if (to.copyStatus(from)) {
        if (this.logger.isDebugEnabled()) {
          this.logger.debug(to);
        }

        this.eventFirer.fire(to, Changed.Literal.INSTANCE);
      }
    }
  }

  public Collection<Gleis> getGleise() {
    return this.gleise.values();
  }

  @Transactional
  public void saveGleis(BereichselementId id) {
    Gleis gleis = this.gleise.get(id);
    if (gleis != null) {
      this.gleisRepository.merge(gleis);
    }
  }

  public List<Fahrstrasse> findFahrstrassen(Gleis start) {
    if (start == null) {
      return List.of();
    }
    return this.fahrstrassen
        .values()
        .stream()
        .filter(fs -> fs.getStart().getId().equals(start.getId()))
        .toList();
  }

  /**
   * Nachbargleis.
   *
   * @param gleis         Nachbargleis
   * @param zaehlrichtung {@code true}, wenn das Nachbargleis bei der Fahrt vom Ausgangsgleis in seiner Zählrichtung durchfahren wird
   */
  public record Nachbar(Gleis gleis, boolean zaehlrichtung) {
  }

  /**
   * Nachbargleis in oder gegen Zählrichtung suchen (abhängig von den aktuellen Weichenstellungen).
   *
   * @param gleis           Ausgangsgleis
   * @param inZaehlrichtung {@code true}: Nachbar nach (in Zählrichtung), {@code false}: Nachbar vor (gegen Zählrichtung)
   * @return Nachbar oder leer, wenn keiner existiert (z. B. Stumpfgleis)
   */
  public Optional<Nachbar> findNachbar(Gleis gleis, boolean inZaehlrichtung) {
    List<Nachbar> nachbarn = findFahrstrassen(gleis)
        .stream()
        .filter(fs -> fs.getStart().isZaehlrichtung() == inZaehlrichtung)
        .filter(this::weichenstellungKorrekt)
        .map(fs -> findGleisById(fs.getEnde().getId()).map(g -> new Nachbar(g, fs.getEnde().isZaehlrichtung())))
        .flatMap(Optional::stream)
        .distinct()
        .toList();

    if (nachbarn.size() > 1) {
      // Darf bei konsistenten Weichenstellungen nicht vorkommen
      this.logger.errorf("Nachbarsuche für %s (%s) mehrdeutig: %s", gleis.getId(),
          inZaehlrichtung ? "in Zählrichtung" : "gegen Zählrichtung", nachbarn);
      return Optional.empty();
    }

    return nachbarn.stream().findFirst();
  }

  public Gleis findGleisVor(Gleis gleis) {
    return findNachbar(gleis, false).map(Nachbar::gleis).orElse(null);
  }

  public Gleis findGleisNach(Gleis gleis) {
    return findNachbar(gleis, true).map(Nachbar::gleis).orElse(null);
  }

  private boolean weichenstellungKorrekt(Fahrstrasse fahrstrasse) {
    for (Fahrstrassenelement fse : fahrstrasse.getElemente()) {
      if (fse.getTyp() == FahrstrassenelementTyp.WEICHE) {
        Weiche weiche = this.weichen.get(fse.getId());
        if (weiche == null || weiche.getStellung() != fse.getWeichenstellung()) {
          return false;
        }
      }
    }

    return true;
  }
}
