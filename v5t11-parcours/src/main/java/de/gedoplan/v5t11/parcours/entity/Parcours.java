package de.gedoplan.v5t11.parcours.entity;

import de.gedoplan.baselibs.persistence.repository.SingleIdEntityRepository;
import de.gedoplan.baselibs.utils.inject.InjectionUtil;
import de.gedoplan.v5t11.parcours.entity.fahrstrasse.Fahrstrasse;
import de.gedoplan.v5t11.parcours.entity.fahrstrasse.FahrstrassenGleis;
import de.gedoplan.v5t11.parcours.entity.fahrstrasse.FahrstrassenSignal;
import de.gedoplan.v5t11.parcours.entity.fahrstrasse.FahrstrassenStatus;
import de.gedoplan.v5t11.parcours.entity.fahrstrasse.FahrstrassenWeiche;
import de.gedoplan.v5t11.parcours.entity.fahrstrasse.Fahrstrassenelement;
import de.gedoplan.v5t11.parcours.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.parcours.entity.fahrweg.Signal;
import de.gedoplan.v5t11.parcours.entity.fahrweg.Weiche;
import de.gedoplan.v5t11.parcours.persistence.FahrstrassenStatusRepository;
import de.gedoplan.v5t11.parcours.persistence.GleisRepository;
import de.gedoplan.v5t11.parcours.persistence.SignalRepository;
import de.gedoplan.v5t11.parcours.persistence.WeicheRepository;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;
import de.gedoplan.v5t11.util.domain.attribute.FahrstrassenFilter;
import de.gedoplan.v5t11.util.domain.attribute.FahrstrassenReservierungsTyp;
import de.gedoplan.v5t11.util.domain.entity.Bereichselement;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.inject.Inject;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;

import com.google.common.collect.MultimapBuilder;
import com.google.common.collect.SetMultimap;
import org.jboss.logging.Logger;

import lombok.Getter;

/**
 * Parcours.
 * <p>
 * Diese Klasse fasst alle zum Parcours gehörenden Elemente zusammen.
 *
 * @author dw
 */
@XmlRootElement(name = "Parcours")
@XmlAccessorType(XmlAccessType.NONE)
public class Parcours {

  Logger logger = Logger.getLogger(Parcours.class);

  @Inject
  FahrstrassenStatusRepository fahrstrassenStatusRepository;

  @Inject
  GleisRepository gleisRepository;

  @Inject
  WeicheRepository weicheRepository;

  @Inject
  SignalRepository signalRepository;

  @XmlElement(name = "Fahrstrasse", type = Fahrstrasse.class)
  @Getter
  private Set<Fahrstrasse> fahrstrassen = new HashSet<>();

  @XmlElement(name = "AutoFahrstrasse")
  @Getter
  private Set<AutoFahrstrasse> autoFahrstrassen = new HashSet<>();

  /**
   * Fahrstrasse liefern.
   *
   * @param bereich Bereich
   * @param name Name
   * @return gefundene Fahrstrasse oder <code>null</code>
   */
  public Fahrstrasse getFahrstrasse(String bereich, String name) {
    return getBereichselement(bereich, name, this.fahrstrassen);
  }

  /**
   * Fahrstrasse liefern.
   *
   * @param id Id
   * @return gefundene Fahrstrasse oder <code>null</code>
   */
  public Fahrstrasse getFahrstrasse(BereichselementId id) {
    return getBereichselement(id.getBereich(), id.getName(), this.fahrstrassen);
  }

  private static <T extends Bereichselement> T getBereichselement(String bereich, String name, Collection<T> set) {
    for (T element : set) {
      if (element.getBereich().equals(bereich) && element.getName().equals(name)) {
        return element;
      }
    }

    return null;
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();

    this.fahrstrassen.forEach(fahrstrasse -> {
      sb.append(String.format("%s zaehlrichtung=%b rank=%d combi=%b\n", fahrstrasse, fahrstrasse.isZaehlrichtung(), fahrstrasse.getRank(), fahrstrasse.isCombi()));

      fahrstrasse.getElemente().forEach(element -> sb.append(String.format("  %s\n", element)));
    });

    return sb.toString();
  }

  private SetMultimap<Gleis, Fahrstrasse> mapStartToFahrstrassen = MultimapBuilder.hashKeys().hashSetValues().build();

  public Set<Fahrstrasse> getFahrstrassenMitStart(Gleis gleis) {
    return this.mapStartToFahrstrassen.get(gleis);
  }

  private void mapStartToFahrstrassenAdd(Iterable<Fahrstrasse> fahrstrassen) {
    fahrstrassen.forEach(f -> mapStartToFahrstrassenAdd(f));
  }

  private void mapStartToFahrstrassenAdd(Fahrstrasse fahrstrasse) {
    Gleis start = fahrstrasse.getStart().getFahrwegelement();
    this.mapStartToFahrstrassen.put(start, fahrstrasse);
  }

  private void mapStartToFahrstrassenRemove(Iterable<Fahrstrasse> fahrstrassen) {
    fahrstrassen.forEach(f -> mapStartToFahrstrassenRemove(f));
  }

  private void mapStartToFahrstrassenRemove(Fahrstrasse fahrstrasse) {
    Gleis start = fahrstrasse.getStart().getFahrwegelement();
    this.mapStartToFahrstrassen.remove(start, fahrstrasse);
  }

  /**
   * Fahrstrassen komplettieren.
   * <p>
   * - Fahrstrassen kombinieren,
   * - Signalstellungen korrigieren,
   * - Doppeleinträge entfernen.
   */
  public void completeFahrstrassen() {
    this.logger.debugf("# Fahrstrassen initial: %d", this.fahrstrassen.size());

    // Umkehrbare Fahrstrassen invers duplizieren
    Set<Fahrstrasse> umkehrFahrstrassen = new HashSet<>();
    this.fahrstrassen.stream().filter(Fahrstrasse::isUmkehrbar).forEach(fs -> umkehrFahrstrassen.add(fs.createUmkehrung()));
    this.fahrstrassen.addAll(umkehrFahrstrassen);
    this.logger.debugf("# UmkehrFahrstrassen: %d", umkehrFahrstrassen.size());

    // Fahrstrassen kombinieren
    int combiAnzahl = 0;

    mapStartToFahrstrassenAdd(this.fahrstrassen);

    Set<Fahrstrasse> zuPruefendeFahrstrassen = this.fahrstrassen;
    while (true) {
      Set<Fahrstrasse> weitereFahrstrassen = new HashSet<>();
      for (Fahrstrasse fahrstrasse1 : zuPruefendeFahrstrassen) {
        for (Fahrstrasse fahrstrasse2 : getFahrstrassenMitStart(fahrstrasse1.getEnde().getFahrwegelement())) {
          Fahrstrasse kombiFahrstrasse = Fahrstrasse.concat(fahrstrasse1, fahrstrasse2);
          if (kombiFahrstrasse != null && !this.fahrstrassen.contains(kombiFahrstrasse)) {
            weitereFahrstrassen.add(kombiFahrstrasse);
          }
        }
      }

      if (weitereFahrstrassen.isEmpty()) {
        break;
      }

      combiAnzahl += weitereFahrstrassen.size();
      this.fahrstrassen.addAll(weitereFahrstrassen);
      mapStartToFahrstrassenAdd(weitereFahrstrassen);

      zuPruefendeFahrstrassen = weitereFahrstrassen;
    }

    this.logger.debugf("# CombiFahrstrassen: %d", combiAnzahl);
  }

  /**
   * Signale auf Langsamfahrt korrigieren, wenn nötig.
   */
  public void adjustLangsamfahrt() {
    this.fahrstrassen.forEach(f -> {
      f.adjustLangsamfahrt();
    });
  }

  /**
   * Noch nicht erzeugte persistente Elemente erzeugen.
   */
  public void addPersistentEntries() {
    // Eindeutige Ids sammeln; es gibt nur wenige verschiedene Fahrwegelemente, aber sehr viele (Combi-)Fahrstrassen
    Set<BereichselementId> statusIds = new HashSet<>();
    Set<BereichselementId> gleisIds = new HashSet<>();
    Set<BereichselementId> weicheIds = new HashSet<>();
    Set<BereichselementId> signalIds = new HashSet<>();

    for (Fahrstrasse fahrstrasse : this.fahrstrassen) {
      statusIds.add(fahrstrasse.getId());

      for (Fahrstrassenelement element : fahrstrasse.getElemente()) {
        if (element instanceof FahrstrassenGleis) {
          gleisIds.add(element.getId());
        } else if (element instanceof FahrstrassenWeiche) {
          weicheIds.add(element.getId());
        } else if (element instanceof FahrstrassenSignal) {
          signalIds.add(element.getId());
        }
      }

      if (fahrstrasse.getStartVorsignalName() != null) {
        signalIds.add(new BereichselementId(fahrstrasse.getStartVorsignalBereich(), fahrstrasse.getStartVorsignalName()));
      }
      if (fahrstrasse.getZielHauptsignalName() != null) {
        signalIds.add(new BereichselementId(fahrstrasse.getZielHauptsignalBereich(), fahrstrasse.getZielHauptsignalName()));
      }
    }

    // Je Typ einmal die vorhandenen Ids lesen und nur fehlende anlegen
    persistMissing(this.fahrstrassenStatusRepository, statusIds, id -> new FahrstrassenStatus(id.getBereich(), id.getName()));
    persistMissing(this.gleisRepository, gleisIds, id -> new Gleis(id.getBereich(), id.getName()));
    persistMissing(this.weicheRepository, weicheIds, id -> new Weiche(id.getBereich(), id.getName()));
    persistMissing(this.signalRepository, signalIds, id -> new Signal(id.getBereich(), id.getName()));
  }

  private static <E extends Bereichselement> void persistMissing(
      SingleIdEntityRepository<BereichselementId, E> repository,
      Set<BereichselementId> ids,
      Function<BereichselementId, E> factory) {
    Set<BereichselementId> missing = new HashSet<>(ids);
    repository.findAll().forEach(e -> missing.remove(e.getId()));
    missing.forEach(id -> repository.persist(factory.apply(id)));
  }

  /**
   * Fahrstrassen suchen.
   *
   * @param beginnGleisId Beginn-Gleis
   * @param endeGleisId Ende-Gleis
   * @param filter Filter (nur freie/reservierte/unkombinierte) oder <code>null</code> für alle
   * @return gefundene Fahrstrassen in aufsteigender Rang-Reihenfolge
   */
  public List<Fahrstrasse> getFahrstrassen(BereichselementId beginnGleisId, BereichselementId endeGleisId, FahrstrassenFilter filter) {
    Stream<Fahrstrasse> stream = this.fahrstrassen.stream();

    if (beginnGleisId != null) {
      stream = stream.filter(fs -> fs.startsWith(beginnGleisId));
    }

    if (endeGleisId != null) {
      stream = stream.filter(fs -> fs.endsWith(endeGleisId));
    }

    if (filter != null) {
      stream = switch (filter) {
        case FREI -> stream.filter(fs -> fs.isFrei(false, false));
        case RESERVIERT -> stream.filter(fs -> fs.getFahrstrassenStatus().getReservierungsTyp() != FahrstrassenReservierungsTyp.UNRESERVIERT);
        case NON_COMBI -> stream.filter(fs -> !fs.isCombi());
      };
    }

    return stream.sorted((fs1, fs2) -> fs1.getRank() - fs2.getRank()).collect(Collectors.toList());
  }

  public void injectFields() {
    InjectionUtil.injectFields(this);
    this.fahrstrassen.forEach(Fahrstrasse::injectFields);
    this.autoFahrstrassen.forEach(AutoFahrstrasse::injectFields);
  }

}
