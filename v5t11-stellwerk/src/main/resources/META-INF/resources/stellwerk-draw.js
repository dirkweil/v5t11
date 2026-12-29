/*
 * Reine Canvas2D-Zeichenfunktionen des Stellwerk-Gleisplans, unverändert übernommen aus stellwerk.js (Zeilen
 * 34-335) - Phase 3c der JSF->Vaadin-Migration. Der bisherige WebSocket-Transport (stellwerk.js, Zeilen 1-32)
 * entfällt; das Auslösen erfolgt jetzt über StellwerkView.executeJs("drawAll(...)") bei jedem Push-Batch.
 */

// Farben stammen aus CSS Custom Properties (siehe stellwerk.css); Werte in Klammern sind Fallbacks.
const COLOR_DEFINITIONS = {
  gleisInaktiv: ["--stw-gleis-inaktiv", "grey"],
  gleisFrei: ["--stw-gleis-frei", "black"],
  gleisBesetzt: ["--stw-gleis-besetzt", "red"],
  fsZug: ["--stw-fs-zug", "lime"],
  fsRangier: ["--stw-fs-rangier", "aqua"],
  fsVorschlag: ["--stw-fs-vorschlag", "white"],
  fsAlternative: ["--stw-fs-alternative", "lightgray"],
  fsDefault: ["--stw-fs-default", "magenta"],
  signalRot: ["--stw-signal-rot", "red"],
  signalGruen: ["--stw-signal-gruen", "lightgreen"],
  signalGelb: ["--stw-signal-gelb", "yellow"],
  signalWeiss: ["--stw-signal-weiss", "white"],
  signalAus: ["--stw-signal-aus", "black"],
  signalKontur: ["--stw-signal-kontur", "black"],
  fahrzeug: ["--stw-fahrzeug", "white"],
  fahrzeugKontur: ["--stw-fahrzeug-kontur", "black"],
  fahrzeugZelle: ["--stw-fahrzeug-zelle", "lightgrey"],
  text: ["--stw-text", "black"],
};

let colors = {};

function loadColors() {
  const style = getComputedStyle(document.documentElement);
  colors = {};
  for (const [key, [property, fallback]] of Object.entries(COLOR_DEFINITIONS)) {
    colors[key] = style.getPropertyValue(property).trim() || fallback;
  }
}

function drawAll(drawCommands) {
  loadColors();
  drawCommands.forEach(drawElement);
}

function drawElement(drawCommand) {
  // console.log('drawElement: ' + JSON.stringify(drawCommand));
  const htmlElement = document.getElementById(drawCommand.uiId);

  if (htmlElement != null) {
    // console.log('htmlElement: ' + htmlElement);
    const ctx = htmlElement.getContext("2d");

    ctx.lineCap = "butt";
    ctx.lineJoin = "round";

    ctx.setTransform(1, 0, 0, 1, 0, 0);
    ctx.clearRect(0, 0, 1000, 1000);

    // Tooltip (z. B. Fahrzeug mit Abstand); leer, wenn der Befehl keinen enthält
    htmlElement.title = drawCommand.t != null ? drawCommand.t : "";

    drawFahrzeugZelle(drawCommand.k, ctx);
    drawInaktiv(drawCommand.i, ctx);
    drawAktiv(drawCommand.a, drawCommand.b, ctx);
    drawFahrstrasse(drawCommand.f, drawCommand.z, drawCommand.a, ctx);
    drawFahrzeug(drawCommand.v, drawCommand.a, ctx);
    drawSignal(drawCommand.s, drawCommand.l, ctx);
    drawName(drawCommand.n, drawCommand.p, ctx);
  }
}

/**
 * Hintergrund einer Zelle, in der eine Fahrzeugposition angezeigt werden kann.
 */
function drawFahrzeugZelle(fahrzeugZelle, ctx) {
  if (fahrzeugZelle) {
    ctx.fillStyle = colors.fahrzeugZelle;
    ctx.fillRect(0, 0, 1000, 1000);
  }
}

/**
 * Fahrzeug: Betriebsnummer komplett oberhalb des Gleises, Pfeil in Fahrtrichtung unterhalb des Gleises.
 * Beides wird entlang der Gleisachse gedreht (analog Gleisnamen), "oben" ist dabei negatives y.
 */
function drawFahrzeug(fahrzeug, aktiveRichtungen, ctx) {
  if (fahrzeug != null) {
    const winkel = richtung2textWinkel(aktiveRichtungen);
    const diagonal = Math.abs(Math.abs(winkel) - Math.PI / 4) < 0.01;

    ctx.setTransform(1, 0, 0, 1, 500, 500);
    ctx.rotate(winkel);

    // Betriebsnummer oberhalb des Gleises
    if (fahrzeug.b) {
      const versatz = diagonal ? 300 : 270;
      ctx.font = diagonal ? "bold 180px Arial" : "bold 230px Arial";
      ctx.textAlign = "center";
      ctx.textBaseline = "bottom";
      ctx.fillStyle = colors.text;
      ctx.fillText(fahrzeug.b, 0, -versatz + 115, diagonal ? 700 : 1000);
    }

    // Pfeil unterhalb des Gleises, parallel zur Gleisachse; zeigt nach +x, falls die Fahrtrichtung mit der
    // Textrichtung übereinstimmt, sonst nach -x (Nordrichtung = 0, Drehung im Uhrzeigersinn wie bei richtung2PiViertel)
    const fahrtWinkel = richtung2PiViertel(fahrzeug.r) * Math.PI / 4;
    const richtung = Math.sin(fahrtWinkel - winkel) >= 0 ? 1 : -1;
    const mitteY = diagonal ? 250 : 240;
    const skala = diagonal ? 0.8 : 1;

    ctx.translate(0, mitteY);
    ctx.scale(richtung * skala, skala);
    ctx.beginPath();
    // Höhe inkl. Kontur höchstens 220 (Band unterhalb der Gleiskante)
    ctx.moveTo(250, 0);
    ctx.lineTo(100, -80);
    ctx.lineTo(100, -30);
    ctx.lineTo(-250, -30);
    ctx.lineTo(-250, 30);
    ctx.lineTo(100, 30);
    ctx.lineTo(100, 80);
    ctx.closePath();
    ctx.lineWidth = 30;
    ctx.strokeStyle = colors.fahrzeugKontur;
    ctx.fillStyle = colors.fahrzeug;
    ctx.fill();
    ctx.stroke();
  }
}

/**
 * Textwinkel (rad) entlang der Gleisachse: Vielfaches von PI/4 im Bereich (-PI/2, PI/2], senkrecht = -PI/2, sodass
 * der Text nie auf dem Kopf steht.
 */
function richtung2textWinkel(aktiveRichtungen) {
  if (aktiveRichtungen == null || aktiveRichtungen.length < 2) {
    return 0;
  }
  const p0 = richtung2endPoint(aktiveRichtungen[0]);
  const p1 = richtung2endPoint(aktiveRichtungen[1]);
  let winkel = Math.round(Math.atan2(p1.y - p0.y, p1.x - p0.x) / (Math.PI / 4)) * (Math.PI / 4);
  if (winkel > Math.PI / 2) {
    winkel -= Math.PI;
  } else if (winkel <= -Math.PI / 2) {
    winkel += Math.PI;
  }
  return Math.abs(winkel - Math.PI / 2) < 0.01 ? -Math.PI / 2 : winkel;
}

function drawInaktiv(inaktiveRichtungen, ctx) {
  if (inaktiveRichtungen != null) {
    ctx.setTransform(1, 0, 0, 1, 0, 0);
    ctx.beginPath();
    ctx.lineWidth = 200;
    ctx.strokeStyle = colors.gleisInaktiv;

    for (inaktiveRichtung of inaktiveRichtungen) {
      const start = richtung2endPoint(inaktiveRichtung);
      ctx.moveTo(start.x, start.y);
      ctx.lineTo(500, 500);
    }

    ctx.stroke();
  }
}

function drawAktiv(aktiveRichtungen, besetzt, ctx) {
  if (aktiveRichtungen != null) {
    ctx.setTransform(1, 0, 0, 1, 0, 0);
    ctx.beginPath();
    ctx.lineWidth = 300;
    ctx.strokeStyle = besetzt ? colors.gleisBesetzt : colors.gleisFrei;

    const start = richtung2endPoint(aktiveRichtungen[0]);
    const ende = richtung2endPoint(aktiveRichtungen[1]);
    ctx.moveTo(start.x, start.y);
    ctx.lineTo(500, 500);
    ctx.lineTo(ende.x, ende.y);
    ctx.stroke();

    // const xxx = richtung2endPoint(aktiveRichtungen[1]);
    // ctx.beginPath();
    // ctx.lineWidth = 100;
    // ctx.strokeStyle = "lightblue";
    // ctx.moveTo(500, 500);
    // ctx.lineTo(xxx.x, xxx.y);
    // ctx.stroke();

  }
}

function drawFahrstrasse(fahrstasse, zaehlrichtung, aktiveRichtungen, ctx) {
  if (fahrstasse != null) {
    ctx.setTransform(1, 0, 0, 1, 500, 500);

    const zaehlrichtungsOffset = zaehlrichtung ? 0 : 4;

    // Richtung des FS-Dreiecks entsprechend der Einfahrtrichtung
    const richtung0 = (richtung2PiViertel(aktiveRichtungen[0]) + 2 + zaehlrichtungsOffset) % 8;

    // Richtung des FS-Dreiecks entsprechend der Ausfahrtrichtung
    const richtung1 = (richtung2PiViertel(aktiveRichtungen[1]) + 6 + zaehlrichtungsOffset) % 8;

    // Mittelwert der beiden Richtungen bilden
    // richtung0 und richtung1 können nur um 0, 1 oder 7 differieren
    // Achtung Sonderfall: Der "Mittelwert" von 0 und 7 ist 7.5
    let richtung = richtung0;
    switch (Math.abs(richtung0 - richtung1)) {
      case 0:
        break;
      case 1:
        richtung = (richtung0 + richtung1) / 2.0;
        break;
      default:
        richtung = (richtung0 + richtung1 + 8) / 2.0;
        break;
    }

    ctx.rotate(richtung * Math.PI / 4);

    ctx.beginPath();
    ctx.lineWidth = 0;

    let right = 220;
    let left = -180;
    let top = -150;
    let bottom = 150;

    switch (fahrstasse) {
      case "Z":
        ctx.fillStyle = colors.fsZug;
        break;

      case "R":
        ctx.fillStyle = colors.fsRangier;
        break;

      case "V":
        ctx.fillStyle = colors.fsVorschlag;
        break;

      case "A":
        ctx.fillStyle = colors.fsAlternative;
        right = 126;
        left = -103;
        top = -107;
        bottom = 107;
        break;

      default:
        ctx.fillStyle = colors.fsDefault;
        break;
    }

    ctx.moveTo(right, 0);
    ctx.lineTo(left, top);
    ctx.lineTo(left, bottom);
    ctx.closePath();
    ctx.fill();

  }
}

function drawSignal(position, lichter, ctx) {
  if (position != null) {
    ctx.setTransform(1, 0, 0, 1, 0, 0);
    ctx.lineWidth = 40;
    ctx.strokeStyle = colors.signalKontur;
    switch (position) {
      default:
        ctx.translate(95, 175);
        break;
      case 'NO':
        ctx.translate(510, 50);
        break;
      case 'O':
        ctx.translate(825, 95);
        break;
      case 'SO':
        ctx.translate(950, 510);
        break;
      case 'S':
        ctx.translate(905, 825);
        break;
      case 'SW':
        ctx.translate(490, 950);
        break;
      case 'W':
        ctx.translate(175, 905);
        break;
      case 'NW':
        ctx.translate(50, 490);
        break;
    }
    ctx.rotate(richtung2PiViertel(position) * Math.PI / 4);

    // Für jedes Licht einen Kreis zeichnen
    let x = 0;
    for (l of lichter) {
      ctx.beginPath();
      switch (l) {
        case "r":
          ctx.fillStyle = colors.signalRot;
          break;
        case "g":
          ctx.fillStyle = colors.signalGruen;
          break;
        case "y":
          ctx.fillStyle = colors.signalGelb;
          break;
        case "w":
          ctx.fillStyle = colors.signalWeiss;
          break;
        default:
          ctx.fillStyle = colors.signalAus;
          break;
      }
      ctx.arc(x + 80, 0, 80, 0, 2 * Math.PI);
      ctx.fill();
      ctx.stroke();

      x += 160;
    }

    // Signalfuß zeichnen
    x += 20;
    ctx.beginPath();
    ctx.moveTo(x, -90);
    ctx.lineTo(x, 90);
    ctx.stroke();

  }
}

function drawName(name, position, ctx) {
  if (name != null) {
    const mitte = richtung2namePoint(position);
    ctx.setTransform(1, 0, 0, 1, mitte.x, mitte.y);
    if (name.length > 2) {
      switch (position) {
        case 'W':
        case 'O':
          ctx.rotate(-Math.PI / 2);
          break;
        case 'NW':
        case 'SO':
          ctx.rotate(-Math.PI / 4);
          break;
        case 'NO':
        case 'SW':
          ctx.rotate(Math.PI / 4);
          break;
      }
    }
    ctx.font = "bold 300px Arial";
    ctx.textAlign = "center";
    ctx.textBaseline = "middle";
    ctx.fillStyle = colors.text;
    ctx.fillText(name, 0, 0);
  }
}

function richtung2endPoint(richtung) {
  switch (richtung) {
    case 'N':
      return {x: 500, y: 0};
    case 'NO':
      return {x: 1000, y: 0};
    case 'O':
      return {x: 1000, y: 500};
    case 'SO':
      return {x: 1000, y: 1000};
    case 'S':
      return {x: 500, y: 1000};
    case 'SW':
      return {x: 0, y: 1000};
    case 'W':
      return {x: 0, y: 500};
    case 'NW':
      return {x: 0, y: 0};
    default:
      return {x: 500, y: 500};
  }
}

function richtung2namePoint(richtung) {
  switch (richtung) {
    case 'N':
      return {x: 500, y: 200};
    case 'NO':
      return {x: 750, y: 250};
    case 'O':
      return {x: 800, y: 500};
    case 'SO':
      return {x: 750, y: 750};
    case 'S':
      return {x: 500, y: 800};
    case 'SW':
      return {x: 250, y: 750};
    case 'W':
      return {x: 200, y: 500};
    case 'NW':
      return {x: 250, y: 250};
    default:
      return {x: 500, y: 500};
  }
}

function richtung2PiViertel(richtung) {
  switch (richtung) {
    default:
      return 0;
    case 'NO':
      return 1;
    case 'O':
      return 2;
    case 'SO':
      return 3;
    case 'S':
      return 4;
    case 'SW':
      return 5;
    case 'W':
      return 6;
    case 'NW':
      return 7;
  }

}
