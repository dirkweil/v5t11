package de.gedoplan.v5t11.leitstand.entity.stellwerk;

import de.gedoplan.v5t11.leitstand.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.leitstand.entity.fahrweg.Weiche;
import de.gedoplan.v5t11.leitstand.persistence.GleisRepository;
import de.gedoplan.v5t11.leitstand.persistence.WeicheRepository;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.inject.Inject;
import jakarta.xml.bind.Unmarshaller;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;

import lombok.Getter;

/**
 * Leeres Stellwerkselement
 *
 * @author dw
 */
@XmlAccessorType(XmlAccessType.NONE)
public class StellwerkEinfachWeiche extends StellwerkElement {

  @Getter
  private StellwerkRichtung stammRichtung;

  @Getter
  private StellwerkRichtung geradeRichtung;

  @Getter
  private StellwerkRichtung abzweigendRichtung;

  @Getter
  private boolean stammIstEinfahrt;

  @Getter
  private StellwerkRichtung labelPos;

  private static final Pattern PATTERN_VORWAERTS = Pattern.compile("(\\w+),(\\w+)\\|(\\w+)");
  private static final Pattern PATTERN_RUECKWAERTS = Pattern.compile("(\\w+)\\|(\\w+),(\\w+)");

  @Inject
  GleisRepository gleisRepository;

  @Inject
  WeicheRepository weicheRepository;

  /**
   * Optional konfigurierter Name des Weichengleises (z. B. "W1+W2", wenn sich mehrere Weichen ein Gleis teilen).
   * Ohne Angabe gilt der aus dem Weichennamen abgeleitete Name.
   */
  @XmlAttribute(name = "gleis")
  private String gleisName;

  @Getter
  private BereichselementId gleisId;

  private void afterUnmarshal(Unmarshaller unmarshaller, Object parent) {
    Matcher matcher = PATTERN_VORWAERTS.matcher(this.lage);
    if (matcher.matches()) {
      this.stammRichtung = StellwerkRichtung.valueOf(matcher.group(1));
      this.geradeRichtung = StellwerkRichtung.valueOf(matcher.group(2));
      this.abzweigendRichtung = StellwerkRichtung.valueOf(matcher.group(3));
      this.stammIstEinfahrt = true;
    } else {
      matcher = PATTERN_RUECKWAERTS.matcher(this.lage);
      if (matcher.matches()) {
        this.stammRichtung = StellwerkRichtung.valueOf(matcher.group(3));
        this.geradeRichtung = StellwerkRichtung.valueOf(matcher.group(1));
        this.abzweigendRichtung = StellwerkRichtung.valueOf(matcher.group(2));
        this.stammIstEinfahrt = false;
      } else {
        throw new IllegalArgumentException("Lage muss bei Weichen das Format s,g|a oder g|a,s haben");
      }
    }

    this.labelPos = findBestLabelPos(this.abzweigendRichtung, this.geradeRichtung, this.stammRichtung);

  }

  @Override
  public void addPersistentEntries() {
    super.addPersistentEntries();

    Weiche weiche = createIfNotPresent(this.weicheRepository, getId(), Weiche::new);

    this.gleisId = new BereichselementId(getBereich(), this.gleisName != null ? this.gleisName : weiche.getGleisName());
    createIfNotPresent(this.gleisRepository, this.gleisId, Gleis::new);
  }

  /**
   * Zugehörige Weiche aus der DB lesen.
   *
   * @return Weiche
   */
  public Weiche findWeiche() {
    return this.weicheRepository.findById(this.getId()).get();
  }

  /**
   * Zugehörigen Gleis aus der DB lesen.
   *
   * @return Gleis
   */
  public Gleis findGleis() {
    return this.gleisRepository.findById(this.gleisId).get();
  }
}
