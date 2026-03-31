package com.foodapp.food.ordering.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.foodapp.food.ordering.entity.MenuItem;
import com.foodapp.food.ordering.entity.Restaurant;

public interface MenuItemRepository extends JpaRepository<MenuItem, Long> {
    List<MenuItem> findByRestaurant(Restaurant restaurant);
    List<MenuItem> findByCategory(String category);
    List<MenuItem> findByRestaurantId(Long restaurantId);
}