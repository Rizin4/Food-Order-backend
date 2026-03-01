package com.food_ordering_backend.service;

import com.food_ordering_backend.dto.request.MenuItemRequest;
import com.food_ordering_backend.dto.response.MenuItemResponse;
import com.food_ordering_backend.entity.MenuItem;
import com.food_ordering_backend.entity.Restaurant;
import com.food_ordering_backend.entity.User;
import com.food_ordering_backend.exception.ResourceNotFoundException;
import com.food_ordering_backend.exception.UnauthorizedException;
import com.food_ordering_backend.repository.MenuItemRepository;
import com.food_ordering_backend.repository.RestaurantRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class MenuItemService {

    @Autowired
    private MenuItemRepository menuItemRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private UserService userService;

    @Transactional(readOnly = true)
    public List<MenuItemResponse> getMenuItemsByRestaurant(Long restaurantId) {
        return menuItemRepository.findByRestaurantIdAndIsAvailableTrue(restaurantId)
                .stream()
                .map(this::mapToMenuItemResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<MenuItemResponse> getMenuItemsByCategory(Long restaurantId, String category) {
        return menuItemRepository.findByRestaurantIdAndCategory(restaurantId, category)
                .stream()
                .map(this::mapToMenuItemResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<MenuItemResponse> getVegetarianItems(Long restaurantId) {
        return menuItemRepository.findByRestaurantIdAndIsVegetarianTrue(restaurantId)
                .stream()
                .map(this::mapToMenuItemResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public MenuItemResponse getMenuItemById(Long id) {
        MenuItem menuItem = menuItemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("MenuItem", "id", id));
        return mapToMenuItemResponse(menuItem);
    }

    @Transactional(readOnly = true)
    public List<String> getCategoriesByRestaurant(Long restaurantId) {
        return menuItemRepository.findCategoriesByRestaurantId(restaurantId);
    }

    @Transactional
    public MenuItemResponse createMenuItem(Long restaurantId, MenuItemRequest request) {

        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant", "id", restaurantId));

        User currentUser = userService.getCurrentUser();

        if (!restaurant.getOwner().getId().equals(currentUser.getId())) {
            throw new UnauthorizedException("You don't have permission to add menu items to this restaurant");
        }

        // NO BUILDER
        MenuItem menuItem = new MenuItem();
        menuItem.setRestaurant(restaurant);
        menuItem.setName(request.getName());
        menuItem.setDescription(request.getDescription());
        menuItem.setPrice(request.getPrice());
        menuItem.setCategory(request.getCategory());
        menuItem.setImageUrl(request.getImageUrl());
        menuItem.setIsAvailable(request.getIsAvailable());
        menuItem.setIsVegetarian(request.getIsVegetarian());

        MenuItem savedMenuItem = menuItemRepository.save(menuItem);

        return mapToMenuItemResponse(savedMenuItem);
    }

    @Transactional
    public MenuItemResponse updateMenuItem(Long restaurantId, Long menuItemId, MenuItemRequest request) {

        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant", "id", restaurantId));

        MenuItem menuItem = menuItemRepository.findByIdAndRestaurantId(menuItemId, restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("MenuItem", "id", menuItemId));

        User currentUser = userService.getCurrentUser();

        if (!restaurant.getOwner().getId().equals(currentUser.getId())) {
            throw new UnauthorizedException("You don't have permission to update this menu item");
        }

        menuItem.setName(request.getName());
        menuItem.setDescription(request.getDescription());
        menuItem.setPrice(request.getPrice());
        menuItem.setCategory(request.getCategory());
        menuItem.setImageUrl(request.getImageUrl());
        menuItem.setIsAvailable(request.getIsAvailable());
        menuItem.setIsVegetarian(request.getIsVegetarian());

        MenuItem updatedMenuItem = menuItemRepository.save(menuItem);

        return mapToMenuItemResponse(updatedMenuItem);
    }

    @Transactional
    public void deleteMenuItem(Long restaurantId, Long menuItemId) {

        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant", "id", restaurantId));

        MenuItem menuItem = menuItemRepository.findByIdAndRestaurantId(menuItemId, restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("MenuItem", "id", menuItemId));

        User currentUser = userService.getCurrentUser();

        if (!restaurant.getOwner().getId().equals(currentUser.getId())) {
            throw new UnauthorizedException("You don't have permission to delete this menu item");
        }

        menuItemRepository.delete(menuItem);
    }

    private MenuItemResponse mapToMenuItemResponse(MenuItem menuItem) {

        MenuItemResponse response = new MenuItemResponse();
        response.setId(menuItem.getId());
        response.setRestaurantId(menuItem.getRestaurant().getId());
        response.setRestaurantName(menuItem.getRestaurant().getName());
        response.setName(menuItem.getName());
        response.setDescription(menuItem.getDescription());
        response.setPrice(menuItem.getPrice());
        response.setCategory(menuItem.getCategory());
        response.setImageUrl(menuItem.getImageUrl());
        response.setIsAvailable(menuItem.getIsAvailable());
        response.setIsVegetarian(menuItem.getIsVegetarian());
        response.setCreatedAt(menuItem.getCreatedAt());
        response.setUpdatedAt(menuItem.getUpdatedAt());

        return response;
    }

    @Transactional(readOnly = true)
    public List<MenuItemResponse> getAllMenuItemsByRestaurant(Long restaurantId) {
        return menuItemRepository.findAllByRestaurantIdWithRestaurant(restaurantId)
                .stream()
                .map(this::mapToMenuItemResponse)
                .collect(Collectors.toList());
    }
}