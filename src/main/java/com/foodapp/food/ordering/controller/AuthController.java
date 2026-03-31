package com.foodapp.food.ordering.controller;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.foodapp.food.ordering.entity.Cart;
import com.foodapp.food.ordering.entity.CartItem;
import com.foodapp.food.ordering.entity.MenuItem;
import com.foodapp.food.ordering.entity.OTPVerification;
import com.foodapp.food.ordering.entity.Restaurant;
import com.foodapp.food.ordering.entity.User;
import com.foodapp.food.ordering.repository.CartItemRepository;
import com.foodapp.food.ordering.repository.CartRepository;
import com.foodapp.food.ordering.repository.MenuItemRepository;
import com.foodapp.food.ordering.repository.OTPRepository;
import com.foodapp.food.ordering.repository.RestaurantRepository;
import com.foodapp.food.ordering.repository.UserRepository;
import com.foodapp.food.ordering.service.EmailService;

@Controller
@RequestMapping("/auth")
public class AuthController {

    @Autowired
    private MenuItemRepository menuItemRepo;

    @Autowired
    private UserRepository userRepo;

    @Autowired
    private RestaurantRepository restaurantRepo;

    @Autowired
    private OTPRepository otpRepo;

    @Autowired
    private EmailService emailService;

    @Autowired
    private CartRepository cartRepo;

    @Autowired
    private CartItemRepository cartItemRepo;

    // ================= OTP GENERATION =================
    @PostMapping("/generate-otp")
    @ResponseBody
    public String generateOtp(@RequestParam String email) {
        String otp = String.valueOf((int) (Math.random() * 900000) + 100000);

        OTPVerification otpEntity = new OTPVerification();
        otpEntity.setEmail(email);
        otpEntity.setOtpCode(otp);
        otpEntity.setExpiryTime(LocalDateTime.now().plusMinutes(5));
        otpEntity.setUsed(false);

        otpRepo.save(otpEntity);
        emailService.sendOtp(email, otp);

        return "OTP sent to email: " + email;
    }

    // ================= SIGNUP =================
    @PostMapping("/signup")
    @ResponseBody
    public String signup(@RequestBody User user) {
        Optional<OTPVerification> otpOpt = otpRepo.findByEmailAndOtpCode(user.getEmail(), user.getOtpCode());
        if (otpOpt.isEmpty()) return "Invalid OTP";

        OTPVerification otp = otpOpt.get();
        if (otp.getExpiryTime().isBefore(LocalDateTime.now())) return "OTP expired";
        otp.setUsed(true);
        otpRepo.save(otp);

        if ("RESTAURANT".equalsIgnoreCase(user.getRole())) {
            Restaurant restaurant = new Restaurant();
            restaurant.setEmail(user.getEmail());
            restaurant.setPassword(user.getPassword());
            restaurant.setOwnerName(user.getFullName());
            restaurant.setRole("RESTAURANT");
            restaurant.setIsVerified(true);
            restaurantRepo.save(restaurant);
            return "Restaurant signup successful";
        } else {
            user.setIsVerified(true);
            userRepo.save(user);
            return "User signup successful";
        }
    }

    // ================= LOGIN =================
    @PostMapping("/login")
    public String login(@RequestParam String email,
                        @RequestParam String password,
                        @RequestParam String role,
                        Model model) {

        if ("USER".equalsIgnoreCase(role)) {
            Optional<User> existingOpt = userRepo.findByEmail(email);
            if (existingOpt.isEmpty()) {
                model.addAttribute("error", "User not found");
                return "login";
            }

            User existing = existingOpt.get();
            if (!existing.getPassword().equals(password)) {
                model.addAttribute("error", "Wrong password");
                return "login";
            }
            if (!existing.getIsVerified()) {
                model.addAttribute("error", "Verify OTP first");
                return "login";
            }

            model.addAttribute("restaurants", restaurantRepo.findAll());
            model.addAttribute("userName", existing.getFullName());
            model.addAttribute("userId", existing.getId()); // For cart actions
            return "user-dashboard";
        } else if ("RESTAURANT".equalsIgnoreCase(role)) {
            Optional<Restaurant> existingOpt = restaurantRepo.findByEmail(email);
            if (existingOpt.isEmpty()) {
                model.addAttribute("error", "Restaurant not found");
                return "login";
            }

            Restaurant existing = existingOpt.get();
            if (!existing.getPassword().equals(password)) {
                model.addAttribute("error", "Wrong password");
                return "login";
            }
            if (!existing.getIsVerified()) {
                model.addAttribute("error", "Verify OTP first");
                return "login";
            }

            model.addAttribute("restaurantName", existing.getRestaurantName());
            return "restaurant-dashboard";
        } else {
            model.addAttribute("error", "Invalid role");
            return "login";
        }
    }

    @GetMapping("/restaurant/{id}")
public String viewMenu(@PathVariable Long id,
                       @RequestParam(required = false) Long userId,
                       Model model) {

    Restaurant restaurant = restaurantRepo.findById(id).orElse(null);
    if (restaurant == null) {
        model.addAttribute("error", "Restaurant not found");
        model.addAttribute("restaurants", restaurantRepo.findAll());
        return "user-dashboard";
    }

    model.addAttribute("restaurant", restaurant);
    model.addAttribute("menuItems", menuItemRepo.findByRestaurant(restaurant));

    if (userId != null) {
        User user = userRepo.findById(userId).orElse(null);
        if (user != null) {
            Cart cart = cartRepo.findByUser(user).orElse(null);
            List<Long> cartItemIds = cart != null
                    ? cartItemRepo.findByCart(cart).stream()
                        .filter(ci -> ci.getMenuItem().getRestaurant().getId().equals(id))
                        .map(ci -> ci.getMenuItem().getId())
                        .toList()
                    : List.of();
            model.addAttribute("cartItemIds", cartItemIds);
            model.addAttribute("userId", userId);
        }
    } else {
        model.addAttribute("cartItemIds", List.of());
    }

    return "restaurant-menu";
}

    // ================= ADD TO CART =================
   @PostMapping("/cart/add")
public String addToCart(@RequestParam Long userId,
                        @RequestParam Long menuItemId,
                        @RequestParam(defaultValue = "1") int quantity) {

    // 1️⃣ Fetch the user
    User user = userRepo.findById(userId).orElse(null);
    if (user == null) {
        return "redirect:/auth/login";
    }

    // 2️⃣ Fetch the menu item
    MenuItem menuItem = menuItemRepo.findById(menuItemId).orElse(null);
    if (menuItem == null) {
        // Redirect safely to restaurant page (no NPE)
        return "redirect:/auth/restaurant/" + (menuItemId != null ? menuItemId : "") + "?userId=" + userId;
    }

    // 3️⃣ Get or create the user's cart
    Cart cart = cartRepo.findByUser(user).orElse(null);
    if (cart == null) {
        cart = new Cart();
        cart.setUser(user);
        cartRepo.save(cart);  // Save new cart first
    }

    // 4️⃣ Check if item is already in cart
    Optional<CartItem> existingCartItemOpt = cartItemRepo.findByCart(cart).stream()
            .filter(ci -> ci.getMenuItem().getId().equals(menuItemId))
            .findFirst();

    if (existingCartItemOpt.isPresent()) {
        // If already in cart, just increase quantity
        CartItem existingCartItem = existingCartItemOpt.get();
        existingCartItem.setQuantity(existingCartItem.getQuantity() + quantity);
        cartItemRepo.save(existingCartItem);
    } else {
        // Otherwise, add new cart item
        CartItem cartItem = new CartItem();
        cartItem.setCart(cart);
        cartItem.setMenuItem(menuItem);
        cartItem.setQuantity(quantity);
        cartItemRepo.save(cartItem);
    }

    // 5️⃣ Redirect back to restaurant menu
    return "redirect:/auth/restaurant/" + menuItem.getRestaurant().getId() + "?userId=" + userId;
}
    @GetMapping("/cart")
public String viewCart(@RequestParam("userId") Long userId, Model model) {

    // Fetch user
    User user = userRepo.findById(userId).orElse(null);
    if (user == null) {
        model.addAttribute("error", "User not found");
        return "login";
    }

    // Fetch cart
    Cart cart = cartRepo.findByUser(user).orElse(null);
    List<CartItem> cartItems = cart != null ? cartItemRepo.findByCart(cart) : List.of();

    // Calculate total
    double total = 0;
    for (CartItem item : cartItems) {
        if (item.getMenuItem() != null) {
            total += item.getMenuItem().getPrice() * item.getQuantity();
        }
    }

    model.addAttribute("cartItems", cartItems);
    model.addAttribute("total", total);
    model.addAttribute("userName", user.getFullName());

    return "cart";  // Thymeleaf template
}
// ================= INCREASE QUANTITY =================
@PostMapping("/cart/increase")
public String increaseQuantity(@RequestParam Long cartItemId, @RequestParam Long userId) {
    CartItem item = cartItemRepo.findById(cartItemId).orElse(null);
    if (item != null) {
        item.setQuantity(item.getQuantity() + 1);
        cartItemRepo.save(item);
    }
    return "redirect:/auth/cart?userId=" + userId;
}

// ================= DECREASE QUANTITY =================
@PostMapping("/cart/decrease")
public String decreaseQuantity(@RequestParam Long cartItemId, @RequestParam Long userId) {
    CartItem item = cartItemRepo.findById(cartItemId).orElse(null);
    if (item != null) {
        if (item.getQuantity() > 1) {
            item.setQuantity(item.getQuantity() - 1);
            cartItemRepo.save(item);
        } else {
            cartItemRepo.delete(item);
        }
    }
    return "redirect:/auth/cart?userId=" + userId;
}

// ================= REMOVE ITEM =================
@PostMapping("/cart/remove")
public String removeItem(@RequestParam Long cartItemId, @RequestParam Long userId) {
    cartItemRepo.deleteById(cartItemId);
    return "redirect:/auth/cart?userId=" + userId;
}

// ================= HELPER TO GET CART MENU ITEM IDS =================
@GetMapping("/cart/item-ids")
@ResponseBody
public List<Long> getCartItemIds(@RequestParam Long userId) {
    User user = userRepo.findById(userId).orElse(null);
    Cart cart = user != null ? cartRepo.findByUser(user).orElse(null) : null;
    if (cart == null) return List.of();
    List<CartItem> cartItems = cartItemRepo.findByCart(cart);
    return cartItems.stream().map(ci -> ci.getMenuItem().getId()).toList();
}
}