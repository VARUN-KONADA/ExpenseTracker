package com.expense.service;

import com.expense.model.User;
import com.expense.repository.UserRepository;
import org.mindrot.jbcrypt.BCrypt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    @Autowired
    private UserRepository userRepository;

    public User register(String username, String password) {
        // Check if username already exists
        if (userRepository.findByUsername(username) != null) {
            return null;
        }

        // Hash the password
        String hashedPassword = BCrypt.hashpw(password, BCrypt.gensalt());

        // Create and save user
        User user = new User();
        user.setUsername(username);
        user.setPassword(hashedPassword);
        
        return userRepository.save(user);
    }

    public User login(String username, String password) {
        User user = userRepository.findByUsername(username);
        
        if (user != null && BCrypt.checkpw(password, user.getPassword())) {
            return user;
        }
        
        return null;
    }
}
