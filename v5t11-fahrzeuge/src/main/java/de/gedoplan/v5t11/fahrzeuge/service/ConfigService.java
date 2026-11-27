package de.gedoplan.v5t11.fahrzeuge.service;

import de.gedoplan.v5t11.util.config.ConfigBase;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import lombok.Getter;

@ApplicationScoped
public class ConfigService extends ConfigBase {

  public static final String PROPERTY_FAHRZEUGE_WEB_URL = "v5t11.fahrzeuge/web/url";
  public static final String DEFAULT_FAHRZEUGE_WEB_URL = "http://v5t11-fahrzeuge:8080";

  public static final String PROPERTY_FAHRZEUGE_INIT_DIR = "v5t11.fahrzeuge/init-dir";

  @Inject
  @ConfigProperty(name = PROPERTY_FAHRZEUGE_WEB_URL, defaultValue = DEFAULT_FAHRZEUGE_WEB_URL)
  @Getter
  String fahrzeugeWebUrl;

  public static final String PROPERTY_FAHRZEUGE_MESSUNG_STRECKE = "v5t11.fahrzeuge.messung.strecke";

  @Inject
  @ConfigProperty(name = PROPERTY_FAHRZEUGE_INIT_DIR)
  Optional<String> fahrzeugeInitDir;

  /**
   * Gleise der Messstrecke (Gleis-Ids im Format <code>name@bereich</code>):
   * linkesUmkehrGleis, linkesAnschlussGleis, messGleis, rechtesAnschlussGleis, rechtesUmkehrGleis.
   */
  @Inject
  @ConfigProperty(name = PROPERTY_FAHRZEUGE_MESSUNG_STRECKE)
  @Getter
  Optional<String[]> fahrzeugeMessungStrecke;

  public Optional<Path> getFahrzeugeInitPath() {
    if (fahrzeugeInitDir.isEmpty()) {
      return Optional.empty();
    }

    Path path = Paths.get(this.fahrzeugeInitDir.get());
    if (!path.isAbsolute()) {
      path = Paths.get(getConfigDir(), this.fahrzeugeInitDir.get());
    }

    return Optional.of(path);
  }
}
