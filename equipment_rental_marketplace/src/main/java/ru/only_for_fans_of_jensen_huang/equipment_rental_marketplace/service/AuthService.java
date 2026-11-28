package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;


import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.RegisterRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity.User;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository.UserRepository;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder =passwordEncoder;
    }

    public void register(RegisterRequest request){
        if(userRepository.existsByEmail(request.email())){
            throw  new ResponseStatusException(HttpStatus.CONFLICT,"Этот email уже зарегистрирован");
        }
        if(request.password().getBytes(StandardCharsets.UTF_8).length > 78){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Пароль должен занимать не больше 72 байт в UTF-8");
        }
        String passwordHash = passwordEncoder.encode(request.password());
        User user = new User(request.name(),request.email(),passwordHash,request.role().toLowerCase(Locale.ROOT));
        userRepository.save(user);
    }
}
