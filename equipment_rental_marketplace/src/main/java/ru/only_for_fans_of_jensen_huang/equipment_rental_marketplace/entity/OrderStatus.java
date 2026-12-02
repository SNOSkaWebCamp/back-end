package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity;

public enum OrderStatus {
    PENDING,          // Заявка отправлена
    AWAITING_DEPOSIT, // Подтверждена, ожидает залога
    IN_RENT,          // В аренде
    COMPLETED,        // Завершена
    DISPUTED,           // Спор
    REJECTED,
    CANCELLED
}