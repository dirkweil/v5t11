package de.gedoplan.v5t11.parcours.service;

import de.gedoplan.v5t11.parcours.entity.Parcours;
import de.gedoplan.v5t11.parcours.persistence.GleisRepository;
import de.gedoplan.v5t11.util.cdi.EventFirer;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import org.jboss.logging.Logger;

@ApplicationScoped
public class ParcoursProducer {

  @Inject
  GleisRepository parcoursRepository;

  @Inject
  VorsignalService vorsignalService;

  @Inject
  Logger logger;

  @Inject
  EventFirer eventFirer;

  @Produces
  @ApplicationScoped
  @Transactional(rollbackOn = Exception.class)
  Parcours createParcours(ConfigService configService) {

    this.logger.debugf("Parcours aus XML lesen");

    long start = System.nanoTime();

    // Parcours aus XML lesen
    Parcours parcours = timed("XML lesen", () -> configService.readXmlConfig("_parcours.xml", Parcours.class));
    timed("injectFields (1)", parcours::injectFields);
    // Schon hier nötig, da completeFahrstrassen auf die persistenten Gleise zugreift
    timed("addPersistentEntries (1)", parcours::addPersistentEntries);

    timed("completeFahrstrassen", parcours::completeFahrstrassen);
    this.logger.infof("Parcours-Laden: %d Fahrstrassen nach completeFahrstrassen", parcours.getFahrstrassen().size());
    timed("adjustLangsamfahrt", parcours::adjustLangsamfahrt);
    timed("injectFields (2)", parcours::injectFields);
    timed("addPersistentEntries (2)", parcours::addPersistentEntries);

    this.logger.infof("Parcours-Laden: Gesamt %d ms", (System.nanoTime() - start) / 1_000_000);

    return parcours;
  }

  private <T> T timed(String phase, java.util.function.Supplier<T> action) {
    long start = System.nanoTime();
    T result = action.get();
    this.logger.infof("Parcours-Laden: %s %d ms", phase, (System.nanoTime() - start) / 1_000_000);
    return result;
  }

  private void timed(String phase, Runnable action) {
    timed(phase, () -> {
      action.run();
      return null;
    });
  }

}
