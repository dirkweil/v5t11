package de.gedoplan.v5t11.fahrzeuge.simulation;

/**
 * "Wahrer" Zustand eines simulierten Fahrzeugs, zur Anzeige.
 *
 * @param betriebsnummer Betriebsnummer
 * @param gleis Gleis ({@code name@bereich}), auf dem die Mitte des Fahrzeugs liegt
 * @param abstand Abstand der Mitte vom Gleisanfang in mm
 * @param zaehlrichtung Fährt das Fahrzeug vorwärts in Zählrichtung?
 * @param istFahrstufe tatsächliche Fahrstufe, vorzeichenbehaftet (negativ: rückwärts)
 * @param geschwindigkeit Geschwindigkeit in mm/s, vorzeichenbehaftet (negativ: rückwärts)
 */
public record FahrzeugSimulationInfo(String betriebsnummer, String gleis, long abstand, boolean zaehlrichtung,
    double istFahrstufe, long geschwindigkeit) {
}
