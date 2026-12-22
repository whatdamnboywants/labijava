package repository;

import exception.DataAccessException;
import exception.DuplicateSubscriptionException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import model.CloudSync;
import model.Contacts;
import model.CorporateSubscription;
import model.PromoCode;
import model.SoftwareLicense;
import model.UserSubscription;

public class SubscriptionRepository {
    public static final String DEFAULT_URL = "jdbc:h2:./data/skyservice_db";
    private final String url;
    private final String user;
    private final String password;

    public SubscriptionRepository(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    public static SubscriptionRepository openDefault() {
        var repository = new SubscriptionRepository(
                System.getProperty("licensing.db.url", DEFAULT_URL), "sa", "");
        repository.initDatabase();
        return repository;
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    public void initDatabase() {
        try (InputStream input = getClass().getResourceAsStream("/schema.sql");
             Connection connection = connect()) {
            if (input == null) {
                throw new IOException("Ресурс schema.sql отсутствует");
            }
            String schema = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            for (String ddl : schema.split(";")) {
                if (!ddl.isBlank()) {
                    try (PreparedStatement statement = connection.prepareStatement(ddl)) {
                        statement.execute();
                    }
                }
            }
        } catch (IOException | SQLException e) {
            throw new DataAccessException("Не удалось открыть базу подписок или создать таблицы.", e);
        }
    }

    public void save(String email, SoftwareLicense license) throws DuplicateSubscriptionException {
        String key = Contacts.email(email);
        license.validateForStorage();
        String phone = license.getPhone() == null ? null : Contacts.phone(license.getPhone());
        try (Connection connection = connect()) {
            connection.setAutoCommit(false);
            try {
                insertLicense(connection, key, phone, license);
                insertOptions(connection, key, license.getAppliedSyncs());
                insertExtraPromos(connection, key, license.getPromoCodes());
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                rollback(connection, e);
                throw e;
            }
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                throw new DuplicateSubscriptionException("Email уже зарегистрирован: " + key);
            }
            throw new DataAccessException("Не удалось сохранить подписку. Проверьте длину полей и доступность базы.", e);
        }
    }

    private void insertLicense(Connection connection, String email, String phone, SoftwareLicense license)
            throws SQLException {
        String sql = """
                INSERT INTO subscriptions (email, phone, owner_name, software_name, sub_type, plan_name,
                    base_price, licenses_count, balance, paid, promo_code, promo_discount, promo_expires_on)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            boolean corporate = license instanceof CorporateSubscription;
            ps.setString(1, email);
            ps.setString(2, phone);
            ps.setString(3, license.getOwnerName());
            ps.setString(4, license.getSoftwareName());
            ps.setString(5, corporate ? "CORPORATE" : "USER");
            ps.setString(6, license.getPlanName());
            ps.setDouble(7, license.getBaseLicensePrice());
            ps.setInt(8, corporate ? ((CorporateSubscription) license).getSeatsCount() : 1);
            ps.setDouble(9, license.getBalance());
            ps.setBoolean(10, license.isPaid());
            if (license.getPromoCodes().isEmpty()) {
                ps.setNull(11, Types.VARCHAR);
                ps.setNull(12, Types.NUMERIC);
                ps.setNull(13, Types.DATE);
            } else {
                bindPromo(ps, 11, license.getPromoCodes().get(0));
            }
            ps.executeUpdate();
        }
    }

    private void insertOptions(Connection connection, String email, List<CloudSync> options) throws SQLException {
        String sql = "INSERT INTO subscription_options (subscription_email, option_name, option_price) VALUES (?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (CloudSync option : options) {
                ps.setString(1, email);
                ps.setString(2, option.getSyncPlanName());
                ps.setDouble(3, option.getBaseSyncPrice());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void insertExtraPromos(Connection connection, String email, List<PromoCode> codes) throws SQLException {
        String sql = """
                INSERT INTO subscription_extra_promos (subscription_email, promo_code, promo_discount, promo_expires_on)
                VALUES (?, ?, ?, ?)
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            // Первый промокод уже записан в обязательные поля основной таблицы.
            for (int i = 1; i < codes.size(); i++) {
                ps.setString(1, email);
                bindPromo(ps, 2, codes.get(i));
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void bindPromo(PreparedStatement ps, int first, PromoCode code) throws SQLException {
        ps.setString(first, code.getCode());
        ps.setDouble(first + 1, code.getDiscountPercent());
        ps.setObject(first + 2, code.getExpirationDate());
    }

    public Optional<SoftwareLicense> findByEmail(String email) {
        return load(Contacts.email(email)).stream().findFirst();
    }

    public List<SoftwareLicense> findAll() {
        return load(null);
    }

    // Один согласованный снимок и три запроса независимо от количества подписок.
    private List<SoftwareLicense> load(String email) {
        Map<String, SoftwareLicense> licenses = new LinkedHashMap<>();
        String subscriptions = "SELECT * FROM subscriptions WHERE email = COALESCE(?, email) ORDER BY email";
        String options = """
                SELECT subscription_email, option_name, option_price FROM subscription_options
                WHERE subscription_email = COALESCE(?, subscription_email) ORDER BY subscription_email, id
                """;
        String promos = """
                SELECT subscription_email, promo_code, promo_discount, promo_expires_on FROM subscription_extra_promos
                WHERE subscription_email = COALESCE(?, subscription_email) ORDER BY subscription_email, id
                """;
        try (Connection connection = connect()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_SERIALIZABLE);
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement ps = connection.prepareStatement(subscriptions)) {
                    ps.setString(1, email);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            SoftwareLicense license = readLicense(rs);
                            licenses.put(license.getEmail(), license);
                        }
                    }
                }
                try (PreparedStatement ps = connection.prepareStatement(options)) {
                    ps.setString(1, email);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            licenses.get(rs.getString("subscription_email")).addSync(
                                    new CloudSync(rs.getString("option_name"), rs.getDouble("option_price")));
                        }
                    }
                }
                try (PreparedStatement ps = connection.prepareStatement(promos)) {
                    ps.setString(1, email);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            licenses.get(rs.getString("subscription_email")).addPromoCode(readPromo(rs));
                        }
                    }
                }
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                rollback(connection, e);
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось прочитать подписки из базы.", e);
        }
        return List.copyOf(licenses.values());
    }

    private SoftwareLicense readLicense(ResultSet rs) throws SQLException {
        String product = rs.getString("software_name");
        String plan = rs.getString("plan_name");
        double price = rs.getDouble("base_price");
        double balance = rs.getDouble("balance");
        SoftwareLicense license = switch (rs.getString("sub_type")) {
            case "USER" -> new UserSubscription(product, price, plan, balance);
            case "CORPORATE" -> new CorporateSubscription(product, price, plan, balance, rs.getInt("licenses_count"));
            default -> throw new SQLException("Неизвестный тип подписки");
        };
        license.setEmail(rs.getString("email"));
        license.setPhone(rs.getString("phone"));
        license.setOwnerName(rs.getString("owner_name"));
        license.setPaid(rs.getBoolean("paid"));
        if (rs.getString("promo_code") != null) {
            license.addPromoCode(readPromo(rs));
        }
        return license;
    }

    private PromoCode readPromo(ResultSet rs) throws SQLException {
        return new PromoCode(rs.getString("promo_code"), rs.getDouble("promo_discount"),
                rs.getObject("promo_expires_on", LocalDate.class));
    }

    /** Проверка остатка и списание выполняются одной командой, включая одновременные оплаты. */
    public OptionalDouble debit(String email, double amount) {
        if (!Double.isFinite(amount) || amount < 0) {
            throw new IllegalArgumentException("Некорректная сумма списания");
        }
        String sql = "UPDATE subscriptions SET balance = ROUND(balance - ?, 2), paid = TRUE WHERE email = ? AND balance >= ?";
        try (Connection connection = connect()) {
            connection.setAutoCommit(false);
            try (PreparedStatement update = connection.prepareStatement(sql);
                 PreparedStatement read = connection.prepareStatement("SELECT balance FROM subscriptions WHERE email = ?")) {
                update.setDouble(1, amount);
                update.setString(2, email);
                update.setDouble(3, amount);
                if (update.executeUpdate() == 0) {
                    connection.rollback();
                    return OptionalDouble.empty();
                }
                read.setString(1, email);
                double balance;
                try (ResultSet rs = read.executeQuery()) {
                    if (!rs.next()) {
                        throw new SQLException("Не удалось прочитать остаток после оплаты");
                    }
                    balance = rs.getDouble(1);
                }
                connection.commit();
                return OptionalDouble.of(balance);
            } catch (SQLException | RuntimeException e) {
                rollback(connection, e);
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось провести оплату в базе.", e);
        }
    }

    private static void rollback(Connection connection, Throwable error) {
        try {
            connection.rollback();
        } catch (SQLException rollbackError) {
            error.addSuppressed(rollbackError);
        }
    }
}
