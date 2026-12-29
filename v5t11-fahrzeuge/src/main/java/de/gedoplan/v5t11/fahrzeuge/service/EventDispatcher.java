package de.gedoplan.v5t11.fahrzeuge.service;

import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeug;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugPosition;
import de.gedoplan.v5t11.fahrzeuge.messaging.OutgoingHandler;
import de.gedoplan.v5t11.fahrzeuge.persistence.FahrzeugRepository;
import de.gedoplan.v5t11.util.cdi.Changed;
import de.gedoplan.v5t11.vaadincommon.navigation.NavigationItem;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import jakarta.enterprise.inject.Default;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.Collection;

import org.jboss.logging.Logger;

@ApplicationScoped
public class EventDispatcher {

  @Inject
  Logger log;

  @Inject
  OutgoingHandler outgoingHandler;

  @Inject
  FahrzeugRepository fahrzeugRepository;

  /**
   * Beim Start alle Positionen einmal senden, damit das Topic (auch nach einem Neuaufbau) den aktuellen Stand enthält.
   */
  @Transactional
  void startup(@Observes StartupEvent event) {
    this.fahrzeugRepository.findOhneZugFahrzeugSortedByBetriebsnummer()
        .forEach(fahrzeug -> this.outgoingHandler.publish(fahrzeug.getPosition()));
  }

  //  void dispatch(@Observes @Default Fahrzeug fahrzeug) {
  //    this.outgoingHandler.publish(fahrzeug);
  //  }

  /**
   * Positionen von Einzel- und Zugfahrzeugen veröffentlichen.
   * Gezogene Fahrzeuge eines Zuges werden nicht gesendet; ihre Position ergibt sich aus der des Zugfahrzeugs.
   */
  void dispatch(@Observes(during = TransactionPhase.AFTER_SUCCESS) @Changed FahrzeugPosition position) {
    Fahrzeug fahrzeug = position.getFahrzeug();
    if (fahrzeug != null && fahrzeug.getZugFahrzeug() != null) {
      return;
    }
    this.outgoingHandler.publish(position);
  }

  /**
   * Fahrzeuge, die neu als gezogene Fahrzeuge in einen Zug eingereiht wurden, aus den gemeldeten Positionen entfernen:
   * Es wird eine Position ohne Gleis gesendet, die bei den Empfängern den bisherigen Eintrag löscht. Die eigene
   * Position der Fahrzeuge bleibt unverändert.
   *
   * @param fahrzeuge neu gezogene Fahrzeuge
   */
  public void meldeGezogene(Collection<Fahrzeug> fahrzeuge) {
    for (Fahrzeug fahrzeug : fahrzeuge) {
      FahrzeugPosition entfernt = new FahrzeugPosition(fahrzeug.getBetriebsnummer());
      entfernt.setLastChangeMillis(System.currentTimeMillis());
      this.outgoingHandler.publish(entfernt);
    }
  }

  void dispatch(@Observes @Default NavigationItem navigationItem) {
    this.outgoingHandler.publish(navigationItem);
  }
}
