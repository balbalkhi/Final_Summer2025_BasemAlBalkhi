package finalexam;

import javafx.application.Application;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.text.Font;
import javafx.stage.Stage;

import java.io.InputStream;
import java.sql.*;
import java.time.LocalDate;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

public class App extends Application {

    // ---------- UI controls ----------
    private TextField txtFullname;
    private TextField txtContact;
    private ComboBox<String> cmbEducation;
    private DatePicker dpDate;
    private TextField txtSalary;
    private Button btnSubmit;
    private Button btnExit;

    // ---------- Validation patterns ----------
    private static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z ]{0,50}");
    private static final Pattern CONTACT_PATTERN = Pattern.compile("\\d{0,10}");
    // allow optional $, up to 8 digits before decimal and up to 2 after
    private static final Pattern SALARY_PATTERN = Pattern.compile("\\$?\\d{0,8}(?:\\.\\d{0,2})?");

    @Override
    public void start(Stage stage) {
        // Create schema/tables on first run (root / Basem123)
        Db.init();

        GridPane root = buildForm();

        Scene scene = new Scene(root, 720, 420);
        stage.setTitle("Final_Summer2025_BasemAlBalkhi");
        stage.setScene(scene);
        stage.show();
    }

    // -------------------- UI --------------------
    private GridPane buildForm() {
        GridPane gp = new GridPane();
        gp.setPadding(new Insets(16));
        gp.setHgap(14);
        gp.setVgap(10);

        // Layout: two columns for labels/inputs + a right column for the company image
        ColumnConstraints c0 = new ColumnConstraints();
        c0.setPercentWidth(22);

        ColumnConstraints c1 = new ColumnConstraints();
        c1.setPercentWidth(48);
        c1.setHgrow(Priority.ALWAYS);

        ColumnConstraints c2 = new ColumnConstraints();
        c2.setPercentWidth(30);

        gp.getColumnConstraints().addAll(c0, c1, c2);

        // Title
        Label title = new Label("Employment Application");
        title.setFont(Font.font(20));
        GridPane.setHalignment(title, HPos.LEFT);
        gp.add(title, 0, 0, 2, 1);

        // Company image (from resources: /company.png). If missing, show text.
        ImageView logoView = new ImageView();
        logoView.setPreserveRatio(true);
        logoView.setFitWidth(180);
        logoView.setFitHeight(120);

        try (InputStream in = App.class.getResourceAsStream("/company.png")) {
            if (in != null) {
                logoView.setImage(new Image(in));
                gp.add(logoView, 2, 0, 1, 4);
            } else {
                Label noImg = new Label("Company Logo\n(put company.png in resources)");
                noImg.setStyle("-fx-border-color: #aaa; -fx-padding: 12; -fx-alignment: center;");
                gp.add(noImg, 2, 0, 1, 4);
            }
        } catch (Exception ex) {
            Label noImg = new Label("Logo load error");
            gp.add(noImg, 2, 0, 1, 4);
        }

        // Fullname
        gp.add(new Label("Fullname (letters, max 50):"), 0, 1);
        txtFullname = new TextField();
        txtFullname.setPromptText("e.g. Basem Al Balkhi");
        txtFullname.setTextFormatter(textFormatter(NAME_PATTERN));
        gp.add(txtFullname, 1, 1);

        // Contact Number
        gp.add(new Label("Contact Number (10 digits):"), 0, 2);
        txtContact = new TextField();
        txtContact.setPromptText("e.g. 4161234567");
        txtContact.setTextFormatter(textFormatter(CONTACT_PATTERN));
        gp.add(txtContact, 1, 2);

        // Highest Education
        gp.add(new Label("Highest Education:"), 0, 3);
        cmbEducation = new ComboBox<>();
        cmbEducation.getItems().addAll("Masters", "Bachelors", "College Diploma");
        cmbEducation.setPromptText("Select education");
        gp.add(cmbEducation, 1, 3);

        // Date (with DatePicker)
        gp.add(new Label("Application Date:"), 0, 4);
        dpDate = new DatePicker();
        dpDate.setPromptText("Choose a date");
        gp.add(dpDate, 1, 4);

        // Salary
        gp.add(new Label("Salary (max 8 digits + 2 decimals):"), 0, 5);
        txtSalary = new TextField();
        txtSalary.setPromptText("$12345678.50");
        txtSalary.setTextFormatter(textFormatter(SALARY_PATTERN));
        gp.add(txtSalary, 1, 5);

        // Buttons
        btnSubmit = new Button("Submit");
        btnExit = new Button("Exit");

        btnSubmit.setOnAction(e -> onSubmit());
        btnExit.setOnAction(e -> btnExit.getScene().getWindow().hide());

        HBox actions = new HBox(10, btnSubmit, btnExit);
        actions.setAlignment(Pos.CENTER_LEFT);
        gp.add(actions, 1, 7);

        return gp;
    }

    private static TextFormatter<String> textFormatter(Pattern pattern) {
        UnaryOperator<TextFormatter.Change> filter = change -> {
            String newText = change.getControlNewText();
            return pattern.matcher(newText).matches() ? change : null;
        };
        return new TextFormatter<>(filter);
    }

    // -------------------- Submit logic --------------------
    private void onSubmit() {
        // Trim & gather values
        String fullname = Optional.ofNullable(txtFullname.getText()).orElse("").trim();
        String contact = Optional.ofNullable(txtContact.getText()).orElse("").trim();
        String education = cmbEducation.getValue();
        LocalDate date = dpDate.getValue();
        String salaryRaw = Optional.ofNullable(txtSalary.getText()).orElse("").trim();

        // Validation
        String err = validate(fullname, contact, education, date, salaryRaw);
        if (!err.isEmpty()) {
            alert(Alert.AlertType.ERROR, "Validation Error", err);
            return;
        }

        // Normalize salary (strip leading $ if present)
        String normalized = salaryRaw.startsWith("$") ? salaryRaw.substring(1) : salaryRaw;
        double salary = Double.parseDouble(normalized);

        // DB insert: applicant -> employment_application
        try (Connection c = Db.get()) {
            c.setAutoCommit(false);

            long applicantId;
            String sqlApplicant = "INSERT INTO applicant(fullname, contact) VALUES(?, ?)";
            try (PreparedStatement ps = c.prepareStatement(sqlApplicant, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, fullname);
                ps.setString(2, contact);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (!rs.next()) throw new SQLException("No generated key for applicant");
                    applicantId = rs.getLong(1);
                }
            }

            String sqlApp = """
                INSERT INTO employment_application(applicant_id, highest_education, apply_date, salary)
                VALUES (?, ?, ?, ?)
            """;
            try (PreparedStatement ps = c.prepareStatement(sqlApp)) {
                ps.setLong(1, applicantId);
                ps.setString(2, education);
                ps.setDate(3, Date.valueOf(date));
                ps.setBigDecimal(4, new java.math.BigDecimal(String.format("%.2f", salary)));
                ps.executeUpdate();
            }

            c.commit();

            alert(Alert.AlertType.INFORMATION, "Success",
                    "Application saved.\n\nApplicant: " + fullname +
                            "\nEducation: " + education +
                            "\nDate: " + date +
                            "\nSalary: $" + String.format("%.2f", salary));

            clearForm();

        } catch (Exception ex) {
            alert(Alert.AlertType.ERROR, "Database Error", ex.getMessage());
            ex.printStackTrace();
        }
    }

    private String validate(String fullname, String contact, String education, LocalDate date, String salaryRaw) {
        StringBuilder sb = new StringBuilder();

        if (fullname.isEmpty() || !fullname.chars().allMatch(ch -> Character.isLetter(ch) || ch == ' ') || fullname.length() > 50) {
            sb.append("- Fullname must be letters/spaces only and ≤ 50 characters.\n");
        }
        if (contact.length() != 10 || !contact.chars().allMatch(Character::isDigit)) {
            sb.append("- Contact Number must be exactly 10 digits.\n");
        }
        if (education == null || education.isBlank()) {
            sb.append("- Highest Education is required.\n");
        }
        if (date == null) {
            sb.append("- Application Date is required.\n");
        }
        if (salaryRaw.isEmpty() || !SALARY_PATTERN.matcher(salaryRaw).matches()) {
            sb.append("- Salary format is invalid. Example: $12345678.50 (up to 8 digits, 2 decimals).\n");
        } else {
            String normalized = salaryRaw.startsWith("$") ? salaryRaw.substring(1) : salaryRaw;
            try {
                // Check the integer part length (<= 8)
                String[] parts = normalized.split("\\.");
                if (parts[0].length() > 8) {
                    sb.append("- Salary integer part must be at most 8 digits.\n");
                }
                if (parts.length == 2 && parts[1].length() > 2) {
                    sb.append("- Salary can have at most 2 decimal places.\n");
                }
                Double.parseDouble(normalized); // final numeric check
            } catch (NumberFormatException nfe) {
                sb.append("- Salary must be numeric.\n");
            }
        }
        return sb.toString();
    }

    private void clearForm() {
        txtFullname.clear();
        txtContact.clear();
        cmbEducation.getSelectionModel().clearSelection();
        dpDate.setValue(null);
        txtSalary.clear();
    }

    private void alert(Alert.AlertType type, String title, String msg) {
        Alert a = new Alert(type);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(msg);
        a.showAndWait();
    }

    public static void main(String[] args) {
        launch();
    }
}
