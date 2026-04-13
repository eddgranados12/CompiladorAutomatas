module org.example.compiladorb {
    requires javafx.controls;
    requires javafx.fxml;


    requires org.kordamp.bootstrapfx.core;
    requires jdk.jsobject;

    opens org.example.compiladorb to javafx.fxml;
    exports org.example.compiladorb;
}