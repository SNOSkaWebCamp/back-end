package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;


import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.RegisterRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.repository.UserRepository;

@Service
public class AuthService {

    private final UserRepository userRepository;

    public AuthService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public void register(RegisterRequest request){
        if(userRepository.existsByEmail(request.email())){
            throw  new ResponseStatusException(HttpStatus.CONFLICT,"Этот email уже зарегистрирован");
        }
    }
}
