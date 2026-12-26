package de.gedoplan.v5t11.leitstand.persistence;

import de.gedoplan.baselibs.persistence.repository.SingleIdEntityRepository;
import de.gedoplan.v5t11.leitstand.entity.fahrzeug.FahrzeugPosition;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;

import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

@ApplicationScoped
@Transactional(rollbackOn = Exception.class)
public class FahrzeugPositionRepository extends SingleIdEntityRepository<String, FahrzeugPosition> {

  /**
   * Fahrzeuge, die laut Position auf einem Gleis stehen, sortiert nach Betriebsnummer.
   *
   * @param gleisId Gleis
   * @return Positionen
   */
  public List<FahrzeugPosition> findByGleisId(BereichselementId gleisId) {
    return this.entityManager
      .createQuery("select p "
        + "from FahrzeugPosition p "
        + "where p.gleisId=:gleisId "
        + "order by p.betriebsnummer", FahrzeugPosition.class)
      .setParameter("gleisId", gleisId)
      .getResultList();
  }

  public void insert(FahrzeugPosition position) {
    this.entityManager.persist(position);
  }

  public void delete(FahrzeugPosition position) {
    this.entityManager.remove(position);
  }
}
