package com.foodapp.food.ordering.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import com.foodapp.food.ordering.entity.Cart;
import com.foodapp.food.ordering.entity.CartItem;
import com.foodapp.food.ordering.entity.Restaurant;
import com.foodapp.food.ordering.entity.User;
import com.foodapp.food.ordering.repository.CartItemRepository;
import com.foodapp.food.ordering.repository.CartRepository;
import com.foodapp.food.ordering.repository.MenuItemRepository;
import com.foodapp.food.ordering.repository.RestaurantRepository;
import com.foodapp.food.ordering.repository.UserRepository;

@Controller
public class PageController {

    @Autowired
    private RestaurantRepository restaurantRepo;

    @Autowired
    private MenuItemRepository menuItemRepo;

    @Autowired
    private CartRepository cartRepo;

    @Autowired
    private CartItemRepository cartItemRepo;

    @Autowired
    private UserRepository userRepo;

    // ================= HOME PAGE =================
    @GetMapping("/")
    public String home() {
        return "index";
    }

    // ================= AUTH PAGES =================
    @GetMapping("/signup")
    public String signup() {
        return "signup";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    // ================= USER DASHBOARD =================
    @GetMapping("/user-dashboard/{userId}")
    public String userDashboard(@PathVariable Long userId, Model model) {
        // Fetch all restaurants
        model.addAttribute("restaurants", restaurantRepo.findAll());

        // Fetch user info
        User user = userRepo.findById(userId).orElse(null);
        if (user != null) {
            model.addAttribute("userName", user.getFullName());
            model.addAttribute("userId", user.getId());
        }

        return "user-dashboard";
    }

    // ================= RESTAURANT DASHBOARD =================
    @GetMapping("/restaurant-dashboard/{restaurantId}")
    public String restaurantDashboard(@PathVariable Long restaurantId, Model model) {
        Restaurant restaurant = restaurantRepo.findById(restaurantId).orElse(null);
        if (restaurant != null) {
            model.addAttribute("restaurantName", restaurant.getRestaurantName());
        }
        return "restaurant-dashboard";
    }

    // ================= VIEW RESTAURANT MENU =================
    @GetMapping("/restaurant/{restaurantId}/menu/{userId}")
    public String viewRestaurantMenu(@PathVariable Long restaurantId,
                                     @PathVariable Long userId,
                                     Model model) {
        Restaurant restaurant = restaurantRepo.findById(restaurantId).orElse(null);
        if (restaurant == null) {
            model.addAttribute("error", "Restaurant not found");
            return "user-dashboard";
        }

        model.addAttribute("restaurant", restaurant);
        model.addAttribute("menuItems", menuItemRepo.findByRestaurant(restaurant));
        model.addAttribute("userId", userId); // For Add-to-Cart buttons
        return "restaurant-menu";
    }

    // ================= VIEW CART =================
    @GetMapping("/cart/{userId}")
    public String viewCart(@PathVariable Long userId, Model model) {
        User user = userRepo.findById(userId).orElse(null);
        if (user == null) {
            model.addAttribute("error", "User not found");
            return "login";
        }

        Cart cart = cartRepo.findByUser(user).orElse(null);
        List<CartItem> cartItems = cart != null ? cartItemRepo.findByCart(cart) : List.of();

        model.addAttribute("cartItems", cartItems);
        model.addAttribute("userName", user.getFullName());
        model.addAttribute("userId", user.getId());

        return "cart"; // cart.html template
    }

    // ================= ORDER HISTORY =================
    @GetMapping("/orders/{userId}")
    public String orders(@PathVariable Long userId, Model model) {
        // For now, we will just show a placeholder page
        model.addAttribute("userId", userId);
        return "orders"; // orders.html template
    }
}