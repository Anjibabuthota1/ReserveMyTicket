package com.reservemyticket.repository;

import com.reservemyticket.config.DatabaseConfig;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import org.springframework.stereotype.Repository;

@Repository
public final class PaymentRepository {
    public void create(Connection connection, long bookingId,
                       String method, BigDecimal amount) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO payments(booking_id, method, amount, status) " +
                "VALUES (?, ?, ?, 'SUCCESS')")) {
            statement.setLong(1, bookingId);
            statement.setString(2, method);
            statement.setBigDecimal(3, amount);
            statement.executeUpdate();
        }
    }

    public void create(long bookingId, String method, BigDecimal amount) throws SQLException {
        try (Connection connection = DatabaseConfig.connect()) {
            create(connection, bookingId, method, amount);
        }
    }
}
