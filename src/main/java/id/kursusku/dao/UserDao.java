package id.kursusku.dao;

import id.kursusku.model.User;
import id.kursusku.util.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class UserDao {

    private final Database database;

    public UserDao(Database database) {
        this.database = database;
    }

    public Optional<User> findByUsername(String username) throws SQLException {
        String sql = "SELECT id, nama, username, password_hash FROM users WHERE username = ?";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                return Optional.of(new User(
                        result.getInt("id"),
                        result.getString("nama"),
                        result.getString("username"),
                        result.getString("password_hash")));
            }
        }
    }
}
