module dccc.edu.javafxdemo {
    requires javafx.controls;
    requires javafx.fxml;

    requires org.controlsfx.controls;
    requires java.desktop;

    opens dccc.edu.javafxdemo to javafx.fxml;
    exports dccc.edu.javafxdemo;
}