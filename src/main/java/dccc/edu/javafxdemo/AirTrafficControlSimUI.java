// JuJu's Airlines - JavaFX Air Traffic Control Simulation with Modern UI Styling
package dccc.edu.javafxdemo;

import javafx.animation.*;
import javafx.application.Application;
import javafx.collections.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;// JuJu's Airlines - JavaFX Air Traffic Control Simulation with Modern UI Styling
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.io.*;
import java.util.*;
public class AirTrafficControlSimUI extends Application {

    private final static int WIDTH = 1200;
    private final static int HEIGHT = 800;
    private final static int SIM_DURATION = 1440;
    private final static int MIN_FLIGHT_SPACING = 10;
    private int currentMinute = 0;
    private int flightNumberCounter = 1;
    private int spacingCounter = 0;
    int numberOfDivertedArrivals = 0;
    int numberOfDeniedDepartures = 0;
    int numberOfDepartures = 0;
    int numberOfArrivals = 0;
    boolean runwayInUseThisMinute = false;

    private final Deque<Flight> arrivalQueue = new ArrayDeque<>();
    private final Deque<Flight> departureQueue = new ArrayDeque<>();
    private final List<Flight> arrivalStats = new ArrayList<>();
    private final List<Flight> departureStats = new ArrayList<>();
    private final List<AnimatedFlight> animatedFlights = new ArrayList<>();

    private final ObservableList<String> LogData = FXCollections.observableArrayList();
    private final Random rand = new Random();

    private GraphicsContext gc;
    private Timeline timeline;
    private Button startBtn, stopBtn, resetBtn, exportBtn, summaryBtn;
    private LineChart<Number, Number> graph;
    private XYChart.Series<Number, Number> arrivalSeries, departureSeries;

    private TextField arrivalRateField, departureRateField;
    private Label arrivalRateLabel, departureRateLabel;

    private double arrivalRate = 0.03;
    private double departureRate = 0.03;

    public static void main(String[] args) {
        launch(args);
    }

    private void showSummary() {
       //  int diverted = (int) LogData.stream().filter(s -> s.contains("ARRIVAL DIVERTED")).count();
      //     int diverted = numberOfDivertedArrivals;
      //    int canceled = numberOfDeniedDepartures--int canceled = (int) LogData.stream().filter(s -> s.contains("DEPARTURE CANCELED")).count();
        // Each operation needs to be multiplied by MIN_FLIGHT_SPACING because runway is occupied during that period.
        int activeFlightOps = (numberOfArrivals + numberOfDepartures) * MIN_FLIGHT_SPACING;
        System.out.println(activeFlightOps);
        double idlePercent = (1.0 - ((double) activeFlightOps / SIM_DURATION)) * 100;
        double avgArrivalWait = arrivalStats.stream().mapToInt(Flight::timeInQueue).average().orElse(0);
        double avgDepartureWait = departureStats.stream().mapToInt(Flight::timeInQueue).average().orElse(0);

        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Simulation Summary");
        alert.setHeaderText("Automated Air Traffic Control Simulator Summary Statistics");
        alert.setContentText(
                "Time simulated: 24:00 hours\n" +
                        "Number of arrivals: " + arrivalStats.size() + "\n" +
                        "Number of departures: " + departureStats.size() + "\n" +
                        "Total flights handled: " + (arrivalStats.size() + departureStats.size()) + "\n" +
                        String.format("Average arrivals/hour: %.2f\n", arrivalStats.size() / 24.0) +
                        String.format("Average departures/hour: %.2f\n", departureStats.size() / 24.0) +
                        "Remaining in arrival queue: " + arrivalQueue.size() + "\n" +
                        "Remaining in departure queue: " + departureQueue.size() + "\n" +
                        "Diverted arrivals: " + numberOfDivertedArrivals + "\n" +
                        "Denied departures: " + numberOfDeniedDepartures + "\n" +
                        String.format("Percent idle runway: %.2f%%\n", idlePercent) +
                        String.format("Average arrival wait: %.2f min\n", avgArrivalWait) +
                        String.format("Average departure wait: %.2f min", avgDepartureWait)
        );
        alert.showAndWait();
    }

    ListView<String> eventLog = new ListView<>(LogData);

    @Override
    public void start(Stage primaryStage) {

        BorderPane root = new BorderPane();
        Scene scene = new Scene(root, WIDTH, HEIGHT);
        try {
            // 1. Get the external form URL of the resource file.
            String cssPath = Objects.requireNonNull(
                    getClass().getResource("/chart-styles.css")
            ).toExternalForm();

            // 2. Add the CSS file to the Scene's list of stylesheets.
            scene.getStylesheets().add(cssPath);

        } catch (NullPointerException e) {
            System.err.println("Error: chart-styles.css not found in resources!");
            // Handle the error appropriately, perhaps by logging it.
        }
        VBox controlPanel = new VBox(10);
        controlPanel.setId("control-panel");

        controlPanel.setPadding(new Insets(10));
        controlPanel.setAlignment(Pos.TOP_CENTER);

        Canvas radarCanvas = new Canvas(WIDTH * 0.5, HEIGHT * 0.65);
        gc = radarCanvas.getGraphicsContext2D();
        eventLog.setPrefHeight(300);
        eventLog.setId("event-log"); // Set ID for styling
        Label header = new Label("  Philadelphia International ATC ✈ Radar Center");
        header.setFont(Font.font("Segoe UI", 26));
        header.setTextFill(Color.AQUA);
        header.setAlignment(Pos.CENTER);
        header.setPrefHeight(60);

        arrivalRateField = new TextField("0.03");
        departureRateField = new TextField("0.03");
        arrivalRateLabel = new Label("Arrival Rate:");
        departureRateLabel = new Label("Departure Rate:");

        arrivalRateLabel.getStyleClass().add("rate-label");
        departureRateLabel.getStyleClass().add("rate-label");
        arrivalRateField.setMaxWidth(60);
        departureRateField.setMaxWidth(60);
        arrivalRateLabel.setTextFill(Color.WHITE);
        departureRateLabel.setTextFill(Color.WHITE);

        HBox rateInputs = new HBox(10, arrivalRateLabel, arrivalRateField, departureRateLabel, departureRateField);
        rateInputs.setAlignment(Pos.CENTER);

        startBtn = new Button("▶ Start");
        stopBtn = new Button("⏸ Stop");
        resetBtn = new Button("🔄 Reset");
        exportBtn = new Button("📁 Export Logs");
        summaryBtn = new Button("📊 Show Summary");
        HBox buttons = new HBox(10, startBtn, stopBtn, resetBtn, exportBtn, summaryBtn);
        buttons.setAlignment(Pos.CENTER);
        startBtn.setId("start-btn");
        stopBtn.setId("stop-btn");
        resetBtn.setId("reset-btn");
        exportBtn.setId("export-btn");
        summaryBtn.setId("summary-btn");

        NumberAxis xAxis = new NumberAxis();
        xAxis.setLabel("Flight Time");
        xAxis.setTickLabelFormatter(new StringConverter<Number>() {
            @Override
            public String toString(Number object) {
                // 'object' is the number of minutes after midnight for the tick mark
                int totalMinutes = object.intValue();
                int hours = totalMinutes / 60;
                int minutes = totalMinutes % 60;

                // Use String.format for 24-hour format (HH:mm)
                // %02d ensures two digits with leading zero padding
                return String.format("%02d:%02d", hours, minutes);
            }

            @Override
            public Number fromString(String string) {
                // Not typically needed for display formatting
                return null;
            }

        });
        xAxis.setLowerBound(0);
        xAxis.setUpperBound(1440);  // 1440 minutes = 24 hours

        // Set tick marks to appear every 60 minutes (every hour)
        xAxis.setTickUnit(60);

        // Optionally, hide the minor tick marks for cleaner display
        xAxis.setMinorTickVisible(false);

        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Flights");
        yAxis.setTickLabelFormatter(new NumberAxis.DefaultFormatter(yAxis) {

            // Override the method that converts the Number (value) to a String (label)
            @Override
            public String toString(Number object) {
                // Truncates decimal part (e.g., 9.8 becomes "9")
                return String.format("%d", object.intValue());
            }
        });


        graph = new LineChart<>(xAxis, yAxis);
        graph.setCreateSymbols(true);
        graph.setId("line-chart"); // Set ID for styling
        graph.setHorizontalGridLinesVisible(false);
        graph.setVerticalGridLinesVisible(false);
        graph.setLegendVisible(true);
        graph.setAnimated(false);
        graph.setPrefHeight(250);

        arrivalSeries = new XYChart.Series<>();
        departureSeries = new XYChart.Series<>();
        arrivalSeries.setName("Arrivals");
        departureSeries.setName("Departures");
        graph.getData().addAll(arrivalSeries, departureSeries);
        Label liveEventLogLabel = new Label("📋 Live Event Log");
        controlPanel.getChildren().addAll(rateInputs, buttons, liveEventLogLabel, eventLog, graph);
        liveEventLogLabel.setId("liveEventLogLabel");
        root.setTop(header);
        root.setCenter(radarCanvas);
        root.setRight(controlPanel);
        root.setId("root-pane");

        primaryStage.setScene(scene);
        primaryStage.setTitle("Philadelphia ATC Simulation");
        primaryStage.show();

        startBtn.setOnAction(e -> {
            try {
                arrivalRate = Double.parseDouble(arrivalRateField.getText());
                departureRate = Double.parseDouble(departureRateField.getText());
            } catch (NumberFormatException ex) {
                arrivalRate = 0.03;
                departureRate = 0.03;
            }
            if (arrivalRate + departureRate > 1.0) {
                postErrorMessage("Configuration Error", "Predicted Arrival/Departure probability configuration error", "Arrival rate + departure rate cannot exceed 1.0 (100%)");
                resetSimulation();
                return;
            }
            startSimulation();
        });

        stopBtn.setOnAction(e -> stopSimulation());
        resetBtn.setOnAction(e -> resetSimulation());
        exportBtn.setOnAction(e -> exportLogs(primaryStage));
        summaryBtn.setOnAction(e -> showSummary());
    }

    private void startSimulation() {
        // update animation about 20 frames per second

        timeline = new Timeline(new KeyFrame(Duration.millis(50), e -> {
            if (currentMinute < SIM_DURATION) {
                simulateMinute();
                updateAnimations();
                drawRadar();
                currentMinute++;
            } else {
                stopSimulation();
            }
        }));
        timeline.setCycleCount(Timeline.INDEFINITE);
        ;
        timeline.play();
    }

    private void stopSimulation() {
        if (timeline != null) timeline.stop();
    }

    private void resetSimulation() {
        if (timeline != null) timeline.stop();
        currentMinute = 0;
        spacingCounter = 0;
        flightNumberCounter = 1;
        flightNumberCounter = 1;
        spacingCounter = 0;
        numberOfDivertedArrivals = 0;
        numberOfDeniedDepartures = 0;
        numberOfDepartures = 0;
        numberOfArrivals = 0;

        arrivalQueue.clear();
        departureQueue.clear();
        arrivalStats.clear();
        departureStats.clear();
        LogData.clear();
        arrivalSeries.getData().clear();
        departureSeries.getData().clear();
        animatedFlights.clear();
        drawRadar();
    }

    private void exportLogs(Stage stage) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Save Log Data");
        fileChooser.setInitialFileName("ATCLog.txt");
        File file = fileChooser.showSaveDialog(stage);
        if (file != null) {
            try (PrintWriter pw = new PrintWriter(file)) {
                LogData.forEach(pw::println);
            } catch (IOException ex) {
                ex.printStackTrace();
            }
        }
    }

    private void simulateMinute() {
        runwayInUseThisMinute = false; // Reset for the new minute

        // Generate and queue flights
        int arrivals = getPoissonRandom(getPoissonRandom(arrivalRate));
        addToArrivalQueue(arrivals);
        int departures = getPoissonRandom(getPoissonRandom(departureRate));
        addToDepartureQueue(departures);

        // 1. Attempt Arrival (Priority)
        processArrivalClearance();

        // 2. Attempt Departure ONLY IF an arrival wasn't cleared and the runway is free
        if (!runwayInUseThisMinute) {
            processDepartureClearance();
        }

        // 3. Track time since last operation (increments every minute)
        spacingCounter++;
    }

    private void simulateMinuteOld() {
        int arrivals = getPoissonRandom(getPoissonRandom(arrivalRate));
        addToArrivalQueue(arrivals);
        removeFromArrivalQueue();
        int departures = getPoissonRandom(getPoissonRandom(departureRate));
        addToDepartureQueue(departures);
        removeFromDepartureQueue();
        spacingCounter++;
    }

    public static void postErrorMessage(String title, String header, String content) {
        // 1. Create a new Alert object and specify the type as ERROR.
        Alert errorAlert = new Alert(Alert.AlertType.ERROR);
        // 2. Set the text for the dialog's title bar, header, and main content.
        errorAlert.setTitle(title);
        errorAlert.setHeaderText(header);
        errorAlert.setContentText(content);
        // 3. Display the dialog and wait for the user to close it.
        errorAlert.showAndWait();
    }

    public void addToArrivalQueue(int arrivals) {
        for (int i = 0; i < arrivals; i++) {
            Flight arrivalFlight = new Flight("AA" + flightNumberCounter++, FlightType.ARRIVAL, currentMinute);
            if (arrivalQueue.size() < 5) {
                arrivalQueue.add(arrivalFlight);
                animatedFlights.add(new AnimatedFlight(arrivalFlight, true));
                LogData.add("ARRIVAL QUEUED: " + arrivalFlight.flightNumber + " at " + formatTime(currentMinute));

            } else {
                this.numberOfDivertedArrivals++;
                LogData.add("Arrival queue full. Flight " + arrivalFlight + " rerouted at: " + currentMinute / 60 + ":" + String.format("%02d", currentMinute % 60) + " hours");
            }
        }
    }

    public void addToDepartureQueue(int departures) {
        for (int i = 0; i < departures; i++) {
            Flight departureFlight = new Flight("UA" + flightNumberCounter++, FlightType.DEPARTURE, currentMinute);
            if (departureQueue.size() < 5) {
                departureQueue.add(departureFlight);
                animatedFlights.add(new AnimatedFlight(departureFlight, false));
                LogData.add("DEPARTURE QUEUED: " + departureFlight.flightNumber + " at " + formatTime(currentMinute));
            } else {
                this.numberOfDeniedDepartures++;
                LogData.add("Departure queue full. Flight " + departureFlight + " departure delayed due air traffic control at: " + currentMinute / 60 + ":" + String.format("%02d", currentMinute % 60) + " hours");
            }
        }
    }

    public void processDepartureClearance() {
        // CONDITION: (Spacing elapsed OR Runway is idle) AND Arrival queue is EMPTY AND a departure is waiting
        boolean canProceed = (spacingCounter >= MIN_FLIGHT_SPACING || spacingCounter == 0)
                && arrivalQueue.isEmpty()
                && !departureQueue.isEmpty();

        if (canProceed) {
            //  Flight departing now
            Flight departureFlight = departureQueue.removeFirst();
            departureFlight.setMinuteOutQueue(currentMinute);
            departureStats.add(departureFlight);

            // Action: Record the operation and reset counters
            spacingCounter = 0;
            runwayInUseThisMinute = true;

            LogData.add("Flight " + departureFlight + " departed at: " + currentMinute / 60 + ":" + String.format("%02d", currentMinute % 60) + " hours");
            numberOfDepartures++;
            int index = LogData.size();
            eventLog.scrollTo(index);
            departureSeries.getData().add(new XYChart.Data<>(currentMinute, departureStats.size()));
        }
        int index = LogData.size();
        eventLog.scrollTo(index);
    }

    public void processArrivalClearance() {
        // CONDITION: (Spacing elapsed OR Runway is idle) AND an arrival is waiting
        boolean canProceed = (spacingCounter >= MIN_FLIGHT_SPACING || spacingCounter == 0) && !arrivalQueue.isEmpty();

        if (canProceed) {
            Flight arrivalFlight = arrivalQueue.removeFirst();
            arrivalFlight.setMinuteOutQueue(currentMinute);
            arrivalStats.add(arrivalFlight);

            // Action: Record the operation and reset counters
            spacingCounter = 0;
            runwayInUseThisMinute = true; // Runway used! Block any other operation this minute.

            LogData.add("Flight " + arrivalFlight + " arrived at: " + currentMinute / 60 + ":" + String.format("%02d", currentMinute % 60) + " hours");
            numberOfArrivals++;
            arrivalSeries.getData().add(new XYChart.Data<>(currentMinute, arrivalStats.size()));
        }
        int index = LogData.size();
        eventLog.scrollTo(index);
    }

    public void removeFromDepartureQueue() {
         if (spacingCounter >= MIN_FLIGHT_SPACING && arrivalQueue.isEmpty() && !departureQueue.isEmpty()) {
            //  Flight departing now
            Flight departureFlight = departureQueue.removeFirst();
            departureFlight.setMinuteOutQueue(currentMinute);
            departureStats.add(departureFlight);
            LogData.add("Flight " + departureFlight + " departed at: " + currentMinute / 60 + ":" + String.format("%02d", currentMinute % 60) + " hours");
            spacingCounter = 0;
            numberOfDepartures++;
            int index = LogData.size();
            eventLog.scrollTo(index);
            departureSeries.getData().add(new XYChart.Data<>(currentMinute, departureStats.size()));
        }
        int index = LogData.size();
        eventLog.scrollTo(index);
    }

    public void removeFromArrivalQueue() {
        
        if (spacingCounter >= MIN_FLIGHT_SPACING && ! arrivalQueue.isEmpty()) {
            Flight arrivalFlight = arrivalQueue.removeFirst();
            arrivalFlight.setMinuteOutQueue(currentMinute);
            arrivalStats.add(arrivalFlight);
            spacingCounter = 0;
            LogData.add("Flight " + arrivalFlight + " arrived at: " + +currentMinute / 60 + ":" + String.format("%02d", currentMinute % 60) + " hours");
            numberOfArrivals++;
            arrivalSeries.getData().add(new XYChart.Data<>(currentMinute, arrivalStats.size()));
        }
        int index = LogData.size();
        eventLog.scrollTo(index);
    }

    //  Not used anymore - equivalent to addToQueue/RemoveFromQueue methods
    private void processArrivals(int arrivals) {
        for (int i = 0; i < arrivals; i++) {
            if (arrivalQueue.size() < 5) {
                Flight f = new Flight("AA" + flightNumberCounter++, FlightType.ARRIVAL, currentMinute);
                arrivalQueue.add(f);
                animatedFlights.add(new AnimatedFlight(f, true));
                LogData.add("ARRIVAL QUEUED: " + f.flightNumber + " at " + formatTime(currentMinute));
            } else {
                LogData.add("ARRIVAL DIVERTED at " + formatTime(currentMinute));
            }
        }

        if ((spacingCounter >= MIN_FLIGHT_SPACING || spacingCounter == 0) && !arrivalQueue.isEmpty()) {
            Flight f = arrivalQueue.poll();
            f.setMinuteOutQueue(currentMinute);
            arrivalStats.add(f);
            spacingCounter = 0;
            LogData.add("ARRIVED: " + f.flightNumber + " at " + formatTime(currentMinute));
            arrivalSeries.getData().add(new XYChart.Data<>(currentMinute, arrivalStats.size()));
        }
        int index = LogData.size();
        eventLog.scrollTo(index);
    }

    //  Not used anymore - equivalent to addToQueue/RemoveFromQueue methods
    private void processDepartures(int departures) {
        for (int i = 0; i < departures; i++) {
            if (departureQueue.size() < 5) {
                Flight f = new Flight("UA" + flightNumberCounter++, FlightType.DEPARTURE, currentMinute);
                departureQueue.add(f);
                animatedFlights.add(new AnimatedFlight(f, false));
                LogData.add("DEPARTURE QUEUED: " + f.flightNumber + " at " + formatTime(currentMinute));
            } else {
                LogData.add("DEPARTURE CANCELED at " + formatTime(currentMinute));
            }
        }

        if (spacingCounter >= MIN_FLIGHT_SPACING && arrivalQueue.isEmpty() && !departureQueue.isEmpty()) {
            Flight f = departureQueue.poll();
            f.setMinuteOutQueue(currentMinute);
            departureStats.add(f);
            spacingCounter = 0;
            LogData.add("DEPARTED: " + f.flightNumber + " at " + formatTime(currentMinute));
            int index = LogData.size();
            eventLog.scrollTo(index);
            departureSeries.getData().add(new XYChart.Data<>(currentMinute, departureStats.size()));
        }
        int index = LogData.size();
        eventLog.scrollTo(index);
    }

    private void updateAnimations() {
        for (AnimatedFlight af : animatedFlights) {
            af.updatePosition();
        }
    }

    private void drawRadar() {
        gc.setFill(Color.web("#0b0c10"));
        gc.fillRect(0, 0, WIDTH * 0.5, HEIGHT * 0.6);

        // Set radar circles 4 of these
        gc.setStroke(Color.CYAN);
        for (int i = 1; i <= 5; i++) {
            gc.strokeOval(50 * i, 50 * i, WIDTH * 0.5 - 100 * i, HEIGHT * 0.6 - 100 * i);
        }

        // Aircraft animations
        for (AnimatedFlight af : animatedFlights) {
            if (af.isArrival)
                gc.setFill(Color.LIGHTSALMON);
            else
                gc.setFill(Color.LIGHTGREEN);

            gc.fillText(af.label, af.x, af.y);
        }
    }

    private int getPoissonRandom(double mean) {
        double L = Math.exp(-mean);
        int k = 0;
        double p = 1.0;
        do {
            p *= rand.nextDouble();
            k++;
        } while (p > L);
        return k - 1;
    }

    private String formatTime(int minutes) {
        return String.format("%02d:%02d", minutes / 60, minutes % 60);
    }

    class AnimatedFlight {
        String label;
        double x, y;
        double dx, dy;
        boolean isArrival;

        public AnimatedFlight(Flight f, boolean isArrival) {
            this.isArrival = isArrival;
            this.label = (isArrival ? "🛬 " : "🛫 ") + f.flightNumber;
            this.x = isArrival ? WIDTH * 0.5 : 0;
            this.y = rand.nextDouble() * HEIGHT * 0.6;
            this.dx = isArrival ? -2 : 2;  //  Arrivals move left, departures right
            this.dy = 0;
        }

        //  Called by updateAnimations
        public void updatePosition() {
            x += dx;
            y += dy;
        }
    }
}

