package id.kursusku.service;

import id.kursusku.dao.UserDao;
import id.kursusku.model.User;
import id.kursusku.util.PasswordHasher;

import java.sql.SQLException;
import java.util.Optional;

public class AuthService {

    private final UserDao userDao;

    public AuthService(UserDao userDao) {
        this.userDao = userDao;
    }

    /** Mengembalikan user jika username dan password cocok. */
    public Optional<User> login(String username, String password) throws SQLException {
        return userDao.findByUsername(username.trim())
                .filter(user -> PasswordHasher.matches(password, user.passwordHash()));
    }
}
