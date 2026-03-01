package com.food_ordering_backend.service;

import com.food_ordering_backend.dto.request.RestaurantRequest;
import com.food_ordering_backend.dto.response.RestaurantResponse;
import com.food_ordering_backend.entity.Restaurant;
import com.food_ordering_backend.entity.Role;
import com.food_ordering_backend.entity.User;
import com.food_ordering_backend.exception.ResourceNotFoundException;
import com.food_ordering_backend.exception.UnauthorizedException;
import com.food_ordering_backend.repository.RestaurantRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class RestaurantService {

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private UserService userService;

    @Transactional(readOnly = true)
    public List<RestaurantResponse> getAllRestaurants() {
        return restaurantRepository.findByIsActiveTrue()
                .stream()
                .map(this::mapToRestaurantResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public RestaurantResponse getRestaurantById(Long id) {
        Restaurant restaurant = restaurantRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant", "id", id));
        return mapToRestaurantResponse(restaurant);
    }

    @Transactional(readOnly = true)
    public List<RestaurantResponse> searchRestaurants(String keyword) {
        return restaurantRepository.searchRestaurants(keyword)
                .stream()
                .map(this::mapToRestaurantResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<RestaurantResponse> getTopRatedRestaurants() {
        return restaurantRepository.findTopRatedRestaurants()
                .stream()
                .map(this::mapToRestaurantResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<RestaurantResponse> getMyRestaurants() {

        User currentUser = userService.getCurrentUser();

        if (!currentUser.getRole().equals(Role.RESTAURANT_ADMIN)) {
            throw new UnauthorizedException("Only restaurant admins can access this resource");
        }

        return restaurantRepository.findByOwnerId(currentUser.getId())
                .stream()
                .map(this::mapToRestaurantResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public RestaurantResponse createRestaurant(RestaurantRequest request) {

        User currentUser = userService.getCurrentUser();

        if (!currentUser.getRole().equals(Role.RESTAURANT_ADMIN)) {
            throw new UnauthorizedException("Only restaurant admins can create restaurants");
        }

        // NO BUILDER
        Restaurant restaurant = new Restaurant();
        restaurant.setOwner(currentUser);
        restaurant.setName(request.getName());
        restaurant.setDescription(request.getDescription());
        restaurant.setAddress(request.getAddress());
        restaurant.setPhoneNumber(request.getPhoneNumber());
        restaurant.setOpeningTime(request.getOpeningTime());
        restaurant.setClosingTime(request.getClosingTime());
        restaurant.setImageUrl(request.getImageUrl());
        restaurant.setIsActive(true);

        Restaurant savedRestaurant = restaurantRepository.save(restaurant);

        return mapToRestaurantResponse(savedRestaurant);
    }

    @Transactional
    public RestaurantResponse updateRestaurant(Long id, RestaurantRequest request) {

        Restaurant restaurant = restaurantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant", "id", id));

        User currentUser = userService.getCurrentUser();

        if (!restaurant.getOwner().getId().equals(currentUser.getId())) {
            throw new UnauthorizedException("You don't have permission to update this restaurant");
        }

        restaurant.setName(request.getName());
        restaurant.setDescription(request.getDescription());
        restaurant.setAddress(request.getAddress());
        restaurant.setPhoneNumber(request.getPhoneNumber());
        restaurant.setOpeningTime(request.getOpeningTime());
        restaurant.setClosingTime(request.getClosingTime());
        restaurant.setImageUrl(request.getImageUrl());

        Restaurant updatedRestaurant = restaurantRepository.save(restaurant);

        return mapToRestaurantResponse(updatedRestaurant);
    }

    @Transactional
    public void deleteRestaurant(Long id) {

        Restaurant restaurant = restaurantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant", "id", id));

        User currentUser = userService.getCurrentUser();

        if (!restaurant.getOwner().getId().equals(currentUser.getId())) {
            throw new UnauthorizedException("You don't have permission to delete this restaurant");
        }

        restaurant.setIsActive(false);
        restaurantRepository.save(restaurant);
    }

    private RestaurantResponse mapToRestaurantResponse(Restaurant restaurant) {

        RestaurantResponse response = new RestaurantResponse();
        response.setId(restaurant.getId());
        response.setOwnerId(restaurant.getOwner().getId());
        response.setOwnerName(restaurant.getOwner().getFullName());
        response.setName(restaurant.getName());
        response.setDescription(restaurant.getDescription());
        response.setAddress(restaurant.getAddress());
        response.setPhoneNumber(restaurant.getPhoneNumber());
        response.setOpeningTime(restaurant.getOpeningTime());
        response.setClosingTime(restaurant.getClosingTime());
        response.setIsActive(restaurant.getIsActive());
        response.setRating(restaurant.getRating());
        response.setImageUrl(restaurant.getImageUrl());
        response.setTotalMenuItems(restaurant.getMenuItems().size());
        response.setCreatedAt(restaurant.getCreatedAt());
        response.setUpdatedAt(restaurant.getUpdatedAt());

        return response;
    }
}