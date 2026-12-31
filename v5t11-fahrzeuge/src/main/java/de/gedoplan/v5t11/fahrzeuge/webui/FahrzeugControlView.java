package de.gedoplan.v5t11.fahrzeuge.webui;

import de.gedoplan.baselibs.utils.util.ResourceUtil;
import de.gedoplan.baselibs.utils.xml.XmlConverter;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeug;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugPosition;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugFunktion;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugFunktion.FahrzeugFunktionsGruppe;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeugdecoder;
import de.gedoplan.v5t11.fahrzeuge.gateway.StatusGateway;
import de.gedoplan.v5t11.fahrzeuge.persistence.FahrzeugRepository;
import de.gedoplan.v5t11.fahrzeuge.service.FahrzeugPositionService;
import de.gedoplan.v5t11.fahrzeuge.simulation.SimulationsService;
import de.gedoplan.v5t11.fahrzeuge.service.ParcoursService;
import de.gedoplan.v5t11.util.cdi.Changed;
import de.gedoplan.v5t11.util.cdi.EventFirer;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;
import de.gedoplan.v5t11.util.domain.attribute.DecoderAdr;
import de.gedoplan.v5t11.vaadincommon.ui.MainLayout;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.contextmenu.MenuItem;
import com.vaadin.flow.component.contextmenu.SubMenu;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.menubar.MenuBar;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.slider.IntegerSlider;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;

import jakarta.annotation.PostConstruct;
import jakarta.inject.Inject;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.eclipse.microprofile.rest.client.inject.RestClient;

/**
 * Vaadin-Pendant zu {@code view/fahrzeugControl.xhtml} + {@code FahrzeugControlPresenter}, inkl. der einfachen,
 * zuvor zurückgestellten Menüpunkte "Basisdaten" ({@code fahrzeugBasics.xhtml}), "Position"
 * ({@code fahrzeugPosition.xhtml}) und "Löschen" ({@code fahrzeugRemoveConfirm.xhtml}) sowie der Menüpunkte
 * "Funktionen" (eigene Route {@link FahrzeugFunctionView}, Pendant zu {@code fahrzeugFunction.xhtml}) und
 * "Zugbildung" (eigene Route {@link FahrzeugTraktionView}, Pendant zu {@code fahrzeugTraktion.xhtml}). Teil der
 * Phase-2-Migration von v5t11-fahrzeuge (siehe /home/dw/.claude/plans/functional-singing-canyon.md).
 * "Gleislängen" (eigene Route {@link GleisMessungView}, Pendant zur inzwischen gelöschten {@code gleisMessung.xhtml}),
 * "Geschwindigkeiten" (eigene Route {@link FahrzeugMessungView}, Pendant zur inzwischen gelöschten
 * {@code fahrzeugMessung.xhtml}) sowie "Programmierung" (eigene Route {@link FahrzeugProgramView}, Pendant zu
 * {@code fahrzeugProgram.xhtml}/{@code FahrzeugProgramPresenter}) — damit ist die JSF→Vaadin-Migration von
 * v5t11-fahrzeuge vollständig abgeschlossen.
 * <p>
 * Steuerungsaktionen (Aktiv/Fahrstufe/Rückwärts/Funktionen) mutieren nie lokal, sondern rufen ausschließlich
 * {@link StatusGateway#changeFahrzeugdecoder} auf; die tatsächliche Aktualisierung kommt asynchron über Kafka
 * zurück ({@code StatusUpdater}) und wird per {@link VaadinChangePushBroadcaster} (Pendant zu
 * {@code v5t11-status/.../VaadinChangePushBroadcaster} aus Phase 1a) verteilt. Anders als dort ist {@link Fahrzeug}
 * ein JPA-Entity, das bei jeder Änderung in einer fremden Transaktion neu geladen wird – Abgleich daher über
 * {@code getId().equals(...)} statt Objektidentität.
 */
@Route(value = "fahrzeug-control", layout = MainLayout.class)
public class FahrzeugControlView extends VerticalLayout implements HasDynamicTitle, BeforeEnterObserver {

  @Inject
  FahrzeugRepository fahrzeugRepository;

  @Inject
  @RestClient
  StatusGateway statusGateway;

  @Inject
  Validator validator;

  @Inject
  CurrentFahrzeugHolder currentFahrzeugHolder;

  @Inject
  LokControllerPresenter lokControllerPresenter;

  @Inject
  ParcoursService parcoursService;

  @Inject
  FahrzeugPositionService fahrzeugPositionService;

  @Inject
  SimulationsService simulationsService;

  @Inject
  EventFirer eventFirer;

  @Inject
  VaadinChangePushBroadcaster pushBroadcaster;

  private final Consumer<Object> changeListener = this::onChanged;

  private Fahrzeug fahrzeug;

  private Checkbox aktivField;
  private IntegerSlider fahrstufeField;
  private Span fahrstufeValueField;
  private Checkbox rueckwaertsField;
  private Span positionField;
  private final Map<String, FunktionenBereich> funktionenBereiche = new LinkedHashMap<>();

  @PostConstruct
  void init() {
    setSizeFull();
    getStyle().set("overflow", "auto");

    this.fahrzeug = getRefreshedFahrzeug();
    if (this.fahrzeug == null) {
      return;
    }

    add(buildHeader());
    add(buildSteuerbereich());
  }

  @Override
  public void beforeEnter(BeforeEnterEvent event) {
    if (this.fahrzeug == null) {
      event.forwardTo(FahrzeugListView.class);
    }
  }

  @Override
  public String getPageTitle() {
    return this.fahrzeug == null ? "v5t11" : this.fahrzeug.getBetriebsnummer() + " - v5t11";
  }

  @Override
  protected void onAttach(AttachEvent attachEvent) {
    super.onAttach(attachEvent);
    this.pushBroadcaster.addListener(this.changeListener);
  }

  @Override
  protected void onDetach(DetachEvent detachEvent) {
    this.pushBroadcaster.removeListener(this.changeListener);
    super.onDetach(detachEvent);
  }

  private void onChanged(Object changed) {
    if (changed instanceof Fahrzeug f && (f.getId().equals(this.fahrzeug.getId()) || this.funktionenBereiche.containsKey(f.getId()))) {
      getUI().ifPresent(ui -> ui.access(this::refreshAll));
    } else if (changed instanceof FahrzeugPosition p && p.getId().equals(this.fahrzeug.getId())) {
      getUI().ifPresent(ui -> ui.access(this::refreshAll));
    }
  }

  private Fahrzeug getRefreshedFahrzeug() {
    Fahrzeug current = this.currentFahrzeugHolder.getCurrentFahrzeug();
    if (current == null) {
      return null;
    }
    if (!this.fahrzeugRepository.isAttached(current)) {
      current = this.fahrzeugRepository.findById(current.getId()).get();
      this.currentFahrzeugHolder.setCurrentFahrzeug(current);
    }
    return current;
  }

  // ---------- Kopfbereich ----------

  private Component buildHeader() {
    Span betriebsnummer = new Span(this.fahrzeug.getBetriebsnummer());
    betriebsnummer.getStyle().set("font-size", "1.75rem").set("font-weight", "bold");

    Image image = new Image("/" + getImage(this.fahrzeug), this.fahrzeug.getBetriebsnummer());
    image.getStyle().set("max-height", "50px").set("margin", "0 1rem");

    Span decoderAdrText = new Span(this.fahrzeug.hatDecoder() ? String.valueOf(decoderAdr()) : "kein Decoder");

    HorizontalLayout left = new HorizontalLayout(betriebsnummer, image, decoderAdrText);
    left.setAlignItems(FlexComponent.Alignment.CENTER);

    Checkbox lokControl1 = buildLokControlCheckbox(0, "1");
    Checkbox lokControl2 = buildLokControlCheckbox(1, "2");

    Button backButton = new Button("zurück", event -> navigateToList());

    HorizontalLayout right = new HorizontalLayout(lokControl1, lokControl2, buildEditMenu(), backButton);
    right.setAlignItems(FlexComponent.Alignment.CENTER);

    HorizontalLayout header = new HorizontalLayout(left, right);
    header.setWidthFull();
    header.setAlignItems(FlexComponent.Alignment.CENTER);
    header.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);

    return header;
  }

  private Checkbox buildLokControlCheckbox(int lokcontrollerNr, String label) {
    LokControllerPresenter.LokcontrollerAdapter adapter = this.lokControllerPresenter.getLokcontrollerAdapter(this.fahrzeug, lokcontrollerNr);

    Checkbox checkbox = new Checkbox(label);
    checkbox.addClassName("toggle-buttons");
    checkbox.setValue(adapter.isAssigned());
    checkbox.addValueChangeListener(event -> {
      if (event.isFromClient()) {
        adapter.setAssigned(event.getValue());
      }
    });
    return checkbox;
  }

  private MenuBar buildEditMenu() {
    MenuBar menuBar = new MenuBar();
    MenuItem bearbeiten = menuBar.addItem("bearbeiten");
    SubMenu subMenu = bearbeiten.getSubMenu();
    subMenu.addItem("Basisdaten", event -> openBasicsDialog());
    subMenu.addItem("Position", event -> openPositionDialog(false));
    if (this.simulationsService.isAktiv()) {
      subMenu.addItem("Auf Gleis setzen (Simulation)", event -> openPositionDialog(true));
    }
    subMenu.addItem("Zugbildung", event -> navigateToTraktion());
    boolean mitDecoder = this.fahrzeug.hatDecoder();
    subMenu.addItem("Funktionen", event -> navigateToFunction()).setEnabled(mitDecoder);
    subMenu.addItem("Programmierung", event -> navigateToProgram());
    subMenu.addItem("Geschwindigkeiten", event -> navigateToFahrzeugMessung()).setEnabled(mitDecoder);
    subMenu.addItem("Gleislängen", event -> navigateToGleisMessung()).setEnabled(mitDecoder);
    subMenu.addSeparator();
    subMenu.addItem(buildExportAnchor(), event -> { });
    subMenu.addSeparator();
    subMenu.addItem("Löschen", event -> openRemoveConfirmDialog());
    return menuBar;
  }

  private Anchor buildExportAnchor() {
    String filename = exportFilename(this.fahrzeug);
    DownloadHandler handler = DownloadHandler.fromInputStream(event -> {
      byte[] xml;
      try {
        xml = XmlConverter.toXml(this.fahrzeug).getBytes(StandardCharsets.UTF_8);
      } catch (Exception e) {
        xml = new byte[0];
      }
      return new DownloadResponse(new ByteArrayInputStream(xml), filename, "application/xml", xml.length);
    }, filename);
    Anchor anchor = new Anchor(handler, "Export");
    anchor.getStyle().set("color", "inherit").set("text-decoration", "none");
    anchor.setDownload(true);
    return anchor;
  }

  private String exportFilename(Fahrzeug fahrzeug) {
    return fahrzeug.getBetriebsnummer().replaceAll("[^a-zA-Z0-9-]", "_") + ".xml";
  }

  private void navigateToProgram() {
    this.currentFahrzeugHolder.setCurrentFahrzeug(this.fahrzeug);
    getUI().ifPresent(ui -> ui.getPage().setLocation("/ui/fahrzeug-program"));
  }

  private void navigateToFunction() {
    this.currentFahrzeugHolder.setCurrentFahrzeug(this.fahrzeug);
    getUI().ifPresent(ui -> ui.getPage().setLocation("/ui/fahrzeug-function"));
  }

  private void navigateToTraktion() {
    this.currentFahrzeugHolder.setCurrentFahrzeug(this.fahrzeug);
    getUI().ifPresent(ui -> ui.getPage().setLocation("/ui/fahrzeug-traktion"));
  }

  private void navigateToGleisMessung() {
    this.currentFahrzeugHolder.setCurrentFahrzeug(this.fahrzeug);
    getUI().ifPresent(ui -> ui.getPage().setLocation("/ui/gleis-messung"));
  }

  private void navigateToFahrzeugMessung() {
    this.currentFahrzeugHolder.setCurrentFahrzeug(this.fahrzeug);
    getUI().ifPresent(ui -> ui.getPage().setLocation("/ui/fahrzeug-messung"));
  }

  private void navigateToList() {
    getUI().ifPresent(ui -> ui.getPage().setLocation("/ui/fahrzeug-list"));
  }

  // ---------- Basisdaten-Dialog ----------

  private void openBasicsDialog() {
    Dialog dialog = new Dialog();
    dialog.setHeaderTitle("Basisdaten bearbeiten");

    TextField beschreibungField = new TextField("Beschreibung");
    beschreibungField.setValue(this.fahrzeug.getBeschreibung() == null ? "" : this.fahrzeug.getBeschreibung());
    beschreibungField.setWidth("30em");

    IntegerField laengeField = new IntegerField("Länge [mm]");
    laengeField.setValue(this.fahrzeug.getLaenge());

    IntegerField motorStartVerzoegerungField = new IntegerField("Motorstartverzögerung [ms]");
    motorStartVerzoegerungField.setMin(0);
    motorStartVerzoegerungField.setValue(this.fahrzeug.getMotorStartVerzoegerung());

    VerticalLayout formLayout = new VerticalLayout(beschreibungField, laengeField, motorStartVerzoegerungField);
    formLayout.setPadding(false);
    dialog.add(formLayout);

    Button saveButton = new Button("speichern", event -> {
      this.fahrzeug.setBeschreibung(beschreibungField.getValue());
      this.fahrzeug.setLaenge(laengeField.getValue() == null ? 0 : laengeField.getValue());
      this.fahrzeug.setMotorStartVerzoegerung(motorStartVerzoegerungField.getValue() == null ? 0 : Math.max(motorStartVerzoegerungField.getValue(), 0));
      if (saveFahrzeug()) {
        dialog.close();
      }
    });
    saveButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
    Button cancelButton = new Button("abbrechen", event -> dialog.close());
    dialog.getFooter().add(cancelButton, saveButton);

    dialog.open();
  }

  // ---------- Position-Dialog ----------

  /**
   * Dialog zum Bearbeiten der Position.
   *
   * @param simulation {@code true}: Fahrzeug in der Simulation auf das Gleis setzen. Es steht danach dort, in der
   *        Simulation und in der Positionsverfolgung.
   */
  private void openPositionDialog(boolean simulation) {
    Dialog dialog = new Dialog();
    dialog.setHeaderTitle(simulation ? "Auf Gleis setzen (Simulation)" : "Position bearbeiten");

    ComboBox<Gleis> gleisField = new ComboBox<>("Gleis");
    gleisField.setItems(this.parcoursService.getGleise());
    gleisField.setItemLabelGenerator(gleis -> gleis.getId().toString());
    gleisField.setClearButtonVisible(true);
    if (this.fahrzeug.getPosition().getGleisId() != null) {
      gleisField.setValue(this.parcoursService.findGleisById(this.fahrzeug.getPosition().getGleisId()).orElse(null));
    }

    IntegerField abstandField = new IntegerField("Abstand vom Gleisbeginn [mm]");
    abstandField.setValue(this.fahrzeug.getPosition().getAbstand());

    Checkbox richtungField = new Checkbox();
    richtungField.addClassName("toggle-buttons");
    richtungField.setValue(this.fahrzeug.getPosition().isZaehlrichtung());
    richtungField.setLabel(richtungField.getValue() ? "in Zählrichtung" : "gegen Zählrichtung");
    richtungField.addValueChangeListener(
      event -> richtungField.setLabel(event.getValue() ? "in Zählrichtung" : "gegen Zählrichtung"));

    VerticalLayout formLayout = new VerticalLayout(gleisField, abstandField, richtungField);
    formLayout.setPadding(false);
    dialog.add(formLayout);

    Button saveButton = new Button("speichern", event -> {
      Gleis gleis = gleisField.getValue();
      if (simulation) {
        if (setzeInSimulation(gleis, abstandField.getValue(), richtungField.getValue())) {
          dialog.close();
        }
        return;
      }
      this.fahrzeug.getPosition().setGleisId(gleis == null ? null : gleis.getId());
      this.fahrzeug.getPosition().setAbstand(abstandField.getValue() == null ? 0 : abstandField.getValue());
      this.fahrzeug.getPosition().setZaehlrichtung(richtungField.getValue());
      this.fahrzeug.getPosition().setLastChangeMillis(System.currentTimeMillis());
      if (saveFahrzeug()) {
        // Positionsänderung veröffentlichen (Kafka-Message über EventDispatcher)
        this.eventFirer.fire(this.fahrzeug.getPosition(), Changed.Literal.INSTANCE);
        dialog.close();
      }
    });
    saveButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
    Button cancelButton = new Button("abbrechen", event -> dialog.close());
    dialog.getFooter().add(cancelButton, saveButton);

    dialog.open();
  }

  private boolean setzeInSimulation(Gleis gleis, Integer abstand, boolean zaehlrichtung) {
    if (gleis == null) {
      Notification.show("Bitte ein Gleis wählen").addThemeVariants(NotificationVariant.LUMO_ERROR);
      return false;
    }

    try {
      this.simulationsService.setzePosition(this.fahrzeug.getBetriebsnummer(), gleis.getId(),
        abstand == null ? 0 : abstand, zaehlrichtung);
    } catch (IllegalArgumentException | NoSuchElementException e) {
      Notification.show(e.getMessage()).addThemeVariants(NotificationVariant.LUMO_ERROR);
      return false;
    }

    // Die Position wurde in der Simulation in einer eigenen Transaktion geändert; Fahrzeug neu lesen
    this.fahrzeugRepository.findById(this.fahrzeug.getBetriebsnummer()).ifPresent(neu -> {
      this.fahrzeug = neu;
      this.currentFahrzeugHolder.setCurrentFahrzeug(neu);
    });
    refreshAll();
    return true;
  }

  private boolean saveFahrzeug() {
    Set<ConstraintViolation<Fahrzeug>> violations = this.validator.validate(this.fahrzeug);
    if (!violations.isEmpty()) {
      String message = violations.stream().map(cv -> cv.getPropertyPath() + " " + cv.getMessage()).reduce((a, b) -> a + "; " + b).orElse("");
      Notification.show(message).addThemeVariants(NotificationVariant.LUMO_ERROR);
      return false;
    }

    if (this.fahrzeug.hatDecoder()) {
      Iterator<FahrzeugFunktion> iterator = this.fahrzeug.getFahrzeugdecoder().getFunktionen().iterator();
      while (iterator.hasNext()) {
        FahrzeugFunktion funktion = iterator.next();
        if (funktion.getMaske() == 0 || funktion.getBeschreibung() == null || funktion.getBeschreibung().strip().isEmpty()) {
          iterator.remove();
        }
      }
    }

    this.fahrzeug = this.fahrzeugRepository.merge(this.fahrzeug);
    this.fahrzeugPositionService.aktualisiereGezogene(this.fahrzeug.getBetriebsnummer());
    this.currentFahrzeugHolder.setCurrentFahrzeug(this.fahrzeug);
    refreshAll();
    return true;
  }

  // ---------- Löschen ----------

  private void openRemoveConfirmDialog() {
    ConfirmDialog dialog = new ConfirmDialog();
    dialog.setHeader("Fahrzeug löschen");
    dialog.setText("Fahrzeug " + this.fahrzeug.getBetriebsnummer() + " wirklich löschen?");
    dialog.setCancelable(true);
    dialog.setConfirmText("löschen");
    dialog.setConfirmButtonTheme("error primary");
    dialog.addConfirmListener(event -> {
      this.fahrzeugRepository.removeById(this.fahrzeug.getId());
      navigateToList();
    });
    dialog.open();
  }

  // ---------- Steuerbereich ----------

  private Component buildSteuerbereich() {
    FormLayout form = new FormLayout();
    form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1));
    form.setWidthFull();
    form.setLabelWidth("160px");

    if (!this.fahrzeug.hatDecoder()) {
      // Fahrzeug ohne Decoder: keine Steuerung möglich, nur Position anzeigen
      this.positionField = new Span();
      form.addFormItem(this.positionField, "Position:");
      this.positionField.setText(getPositionsbeschreibung());
      return form;
    }

    this.aktivField = new Checkbox("inaktiv");
    this.aktivField.addClassName("toggle-buttons");
    this.aktivField.addValueChangeListener(event -> {
      this.aktivField.setLabel(event.getValue() ? "aktiv" : "inaktiv");
      if (event.isFromClient()) {
        this.statusGateway.changeFahrzeugdecoder(decoderAdr(), event.getValue(), null, null, null, null);
      }
    });
    form.addFormItem(this.aktivField, "Aktiv:");

    this.fahrstufeValueField = new Span();
    this.fahrstufeValueField.getStyle().set("width", "3em").set("flex", "0 0 auto");
    this.fahrstufeField = new IntegerSlider();
    this.fahrstufeField.setMin(0);
    this.fahrstufeField.setMax(decoderAdr().getSystemTyp().getMaxFahrstufe());
    this.fahrstufeField.addValueChangeListener(event -> {
      this.fahrstufeValueField.setText(String.valueOf(event.getValue() != null ? event.getValue() : 0));
      if (event.isFromClient() && event.getValue() != null) {
        int fahrstufe = event.getValue();
        int max = decoderAdr().getSystemTyp().getMaxFahrstufe();
        if (fahrstufe >= 0 && fahrstufe <= max) {
          this.statusGateway.changeFahrzeugdecoder(decoderAdr(), null, fahrstufe, null, null, null);
        } else {
          Notification notification = Notification.show("ungültige Fahrstufe: " + fahrstufe, 3000, Notification.Position.BOTTOM_START);
          notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
          this.fahrstufeField.setValue(this.fahrzeug.getFahrzeugdecoder().getFahrstufe());
        }
      }
    });
    this.rueckwaertsField = new Checkbox("vorwärts");
    this.rueckwaertsField.addClassName("toggle-buttons");
    this.rueckwaertsField.addValueChangeListener(event -> {
      this.rueckwaertsField.setLabel(event.getValue() ? "rückwärts" : "vorwärts");
      if (event.isFromClient()) {
        this.statusGateway.changeFahrzeugdecoder(decoderAdr(), null, null, null, null, event.getValue());
      }
    });
    HorizontalLayout fahrstufeLayout = new HorizontalLayout(this.fahrstufeValueField, this.fahrstufeField, this.rueckwaertsField);
    fahrstufeLayout.setAlignItems(FlexComponent.Alignment.CENTER);
    fahrstufeLayout.setFlexGrow(1, this.fahrstufeField);
    form.addFormItem(fahrstufeLayout, "Fahrstufe:");

    this.positionField = new Span();
    form.addFormItem(this.positionField, "Position:");

    FunktionenBereich zugBereich = new FunktionenBereich(this.fahrzeug.getBetriebsnummer(), true);
    this.funktionenBereiche.put(this.fahrzeug.getId(), zugBereich);
    zugBereich.build(form, this.fahrzeug);

    for (Fahrzeug gezogenes : this.fahrzeug.getGezogeneFahrzeuge()) {
      if (!gezogenes.hatDecoder() || gezogenes.getFahrzeugdecoder().getFunktionen().isEmpty()) {
        continue;
      }
      Span heading = new Span(gezogenes.getBetriebsnummer());
      heading.getStyle().set("font-weight", "bold").set("margin-top", "1rem");
      form.add(heading);
      FunktionenBereich bereich = new FunktionenBereich(gezogenes.getBetriebsnummer(), false);
      this.funktionenBereiche.put(gezogenes.getId(), bereich);
      bereich.build(form, gezogenes);
    }

    refreshAll();

    return form;
  }

  /**
   * Funktionen eines Fahrzeugs (Zugfahrzeug oder gezogenes Fahrzeug). Gesteuert wird jeweils über den Decoder des
   * betreffenden Fahrzeugs.
   */
  private class FunktionenBereich {
    private final String betriebsnummer;
    private final boolean mitLicht;
    private final Map<FahrzeugFunktion, Checkbox> funktionCheckboxes = new LinkedHashMap<>();
    private Checkbox lichtCheckbox;

    FunktionenBereich(String betriebsnummer, boolean mitLicht) {
      this.betriebsnummer = betriebsnummer;
      this.mitLicht = mitLicht;
    }

    void build(FormLayout form, Fahrzeug f) {
      DecoderAdr adr = f.getFahrzeugdecoder().getDecoderAdr();
      for (FahrzeugFunktionsGruppe gruppe : gruppen(f)) {
        FlexLayout row = new FlexLayout();
        row.getStyle().set("flex-wrap", "wrap").set("gap", "0.5rem");
        row.setAlignItems(FlexComponent.Alignment.CENTER);

        if (gruppe == FahrzeugFunktionsGruppe.FL && this.mitLicht) {
          this.lichtCheckbox = new Checkbox("Licht");
          this.lichtCheckbox.addClassName("toggle-buttons");
          this.lichtCheckbox.addValueChangeListener(event -> {
            if (event.isFromClient()) {
              FahrzeugControlView.this.statusGateway.changeFahrzeugdecoder(adr, null, null, null, event.getValue(), null);
            }
          });
          row.add(this.lichtCheckbox);
        }

        for (FahrzeugFunktion funktion : funktionenOfGruppe(f, gruppe)) {
          Checkbox checkbox = new Checkbox(funktion.getBeschreibung());
          checkbox.addClassName("toggle-buttons");
          checkbox.addValueChangeListener(event -> {
            if (event.isFromClient()) {
              toggleFunktion(f.getId(), adr, funktion, event.getValue());
            }
          });
          this.funktionCheckboxes.put(funktion, checkbox);
          row.add(checkbox);
        }

        if (row.getComponentCount() > 0) {
          form.addFormItem(row, gruppe.getName() + ":");
        }
      }
    }

    void refresh(Fahrzeug f) {
      Fahrzeugdecoder decoder = f.getFahrzeugdecoder();
      int fktBits = decoder.getFktBits();
      if (this.lichtCheckbox != null) {
        this.lichtCheckbox.setValue(decoder.isLicht());
      }
      this.funktionCheckboxes.forEach((funktion, checkbox) -> checkbox.setValue((fktBits & funktion.getMaske()) == funktion.getWert()));
    }

    private List<FahrzeugFunktionsGruppe> gruppen(Fahrzeug f) {
      return Stream.concat(
          this.mitLicht ? Stream.of(FahrzeugFunktionsGruppe.FL) : Stream.<FahrzeugFunktionsGruppe>empty(),
          f.getFahrzeugdecoder().getFunktionen().stream().map(FahrzeugFunktion::getGruppe))
        .sorted()
        .distinct()
        .collect(Collectors.toList());
    }
  }

  private List<FahrzeugFunktion> funktionenOfGruppe(Fahrzeug f, FahrzeugFunktionsGruppe gruppe) {
    return f.getFahrzeugdecoder().getFunktionen().stream()
      .filter(fkt -> fkt.getGruppe() == gruppe)
      .sorted(Comparator.comparing(FahrzeugFunktion::getBeschreibung, Collator.getInstance()))
      .collect(Collectors.toList());
  }

  private void toggleFunktion(String fahrzeugId, DecoderAdr adr, FahrzeugFunktion funktion, boolean aktiv) {
    // aktuellen Stand des betreffenden Fahrzeugs verwenden (nicht den beim Aufbau der View gelesenen)
    Fahrzeug target = this.fahrzeug.getId().equals(fahrzeugId)
      ? this.fahrzeug
      : this.fahrzeug.getGezogeneFahrzeuge().stream().filter(g -> g.getId().equals(fahrzeugId)).findFirst().orElse(null);
    if (target == null) {
      return;
    }
    int fktBits = target.getFahrzeugdecoder().getFktBits() & ~funktion.getMaske();
    if (aktiv) {
      fktBits |= funktion.getWert();
    }
    this.statusGateway.changeFahrzeugdecoder(adr, null, null, fktBits, null, null);
  }

  private void refreshAll() {
    // Kein currentFahrzeugHolder.setCurrentFahrzeug(...) hier: dieser Pfad wird auch vom Push-Handler
    // (onChanged) aus ui.access(...) heraus aufgerufen, ohne aktiven @SessionScoped-Kontext. Die Bridge wird
    // stattdessen direkt vor jeder Navigation gesetzt (siehe navigateToJsf/saveFahrzeug), wo garantiert ein
    // echter Request/Klick vorliegt.
    this.fahrzeug = this.fahrzeugRepository.findById(this.fahrzeug.getId()).get();

    if (!this.fahrzeug.hatDecoder()) {
      if (this.positionField != null) {
        this.positionField.setText(getPositionsbeschreibung());
      }
      return;
    }

    Fahrzeugdecoder decoder = this.fahrzeug.getFahrzeugdecoder();
    this.aktivField.setValue(decoder.isAktiv());
    this.aktivField.setLabel(decoder.isAktiv() ? "aktiv" : "inaktiv");
    this.fahrstufeField.setValue(decoder.getFahrstufe());
    this.fahrstufeValueField.setText(String.valueOf(decoder.getFahrstufe()));
    this.rueckwaertsField.setValue(decoder.isRueckwaerts());
    this.rueckwaertsField.setLabel(decoder.isRueckwaerts() ? "rückwärts" : "vorwärts");
    this.positionField.setText(getPositionsbeschreibung());
    refreshFunktionen();
  }

  private void refreshFunktionen() {
    refreshFunktionen(this.fahrzeug);
    for (Fahrzeug gezogenes : this.fahrzeug.getGezogeneFahrzeuge()) {
      refreshFunktionen(gezogenes);
    }
  }

  private void refreshFunktionen(Fahrzeug f) {
    FunktionenBereich bereich = this.funktionenBereiche.get(f.getId());
    if (bereich != null) {
      bereich.refresh(f);
    }
  }

  private String getPositionsbeschreibung() {
    BereichselementId gleisId = this.fahrzeug.getPosition().getGleisId();
    if (gleisId == null) {
      return "unbekannt";
    }

    return String.format("%s, %d mm, %s Zählrichtung",
      gleisId,
      this.fahrzeug.getPosition().getAbstand(),
      this.fahrzeug.getPosition().isZaehlrichtung() ? "in" : "gegen");
  }

  private DecoderAdr decoderAdr() {
    return this.fahrzeug.getFahrzeugdecoder().getDecoderAdr();
  }

  private String getImage(Fahrzeug fahrzeug) {
    if (fahrzeug.getBetriebsnummer() != null) {
      String name = fahrzeug.getBetriebsnummer().replaceAll("\\s+", "_");
      while (!name.isEmpty()) {
        String resourceName = "images/" + name + ".png";
        if (ResourceUtil.getResource("META-INF/resources/" + resourceName) != null) {
          return resourceName;
        }

        name = name.substring(0, name.length() - 1);
      }
    }

    return "images/" + fahrzeug.getFahrzeugTyp().name() + ".png";
  }

}
