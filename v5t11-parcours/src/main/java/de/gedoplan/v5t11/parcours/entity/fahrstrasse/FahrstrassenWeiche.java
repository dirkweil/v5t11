package de.gedoplan.v5t11.parcours.entity.fahrstrasse;

import de.gedoplan.v5t11.parcours.entity.fahrweg.Weiche;
import de.gedoplan.v5t11.parcours.persistence.WeicheRepository;
import de.gedoplan.v5t11.util.domain.attribute.FahrstrassenelementTyp;
import de.gedoplan.v5t11.util.domain.attribute.WeichenStellung;

import jakarta.inject.Inject;
import jakarta.json.bind.annotation.JsonbTransient;
import jakarta.xml.bind.Unmarshaller;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;

import lombok.Getter;
import lombok.NoArgsConstructor;

@XmlAccessorType(XmlAccessType.NONE)
@NoArgsConstructor
public class FahrstrassenWeiche extends FahrstrassenGeraet {

  @Inject
  WeicheRepository weicheRepository;

  @Getter
  @XmlAttribute
  private WeichenStellung stellung;

  @Getter
  @XmlAttribute
  private Integer limit;

  @Override
  @JsonbTransient
  public Weiche getFahrwegelement() {
    return this.weicheRepository
      .findById(getId())
      .orElseThrow(() -> new IllegalStateException("Weiche nicht vorhanden: " + getId()));
  }

  @Override
  public void createFahrwegelement() {
    if (this.weicheRepository.findById(getId()).isEmpty()) {
      this.weicheRepository.persist(new Weiche(getBereich(), getName()));
    }
  }

  @Override
  @JsonbTransient
  public int getRank() {
    return this.stellung == WeichenStellung.ABZWEIGEND ? 1 : 0;
  }

  @Override
  public FahrstrassenelementTyp getTyp() {
    return FahrstrassenelementTyp.WEICHE;
  }

  @SuppressWarnings("unused")
  private void afterUnmarshal(Unmarshaller unmarshaller, Object parent) {
    // Falls Limit nicht angegeben, für ABZWEIGEND Standardwert einsetzen
    if (this.limit == null) {
      if (this.stellung == WeichenStellung.ABZWEIGEND) {
        this.limit = 40;
      }
    } else if (this.limit <= 0) {
      // Limit 0 oder kleiner bedeutet "kein Limit"
      this.limit = null;
    }
  }

}
