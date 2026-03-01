package com.food_ordering_backend.service;

import com.food_ordering_backend.dto.request.OrderItemRequest;
import com.food_ordering_backend.dto.request.OrderRequest;
import com.food_ordering_backend.dto.response.OrderItemResponse;
import com.food_ordering_backend.dto.response.OrderResponse;
import com.food_ordering_backend.entity.*;
import com.food_ordering_backend.exception.BadRequestException;
import com.food_ordering_backend.exception.ResourceNotFoundException;
import com.food_ordering_backend.exception.UnauthorizedException;
import com.food_ordering_backend.repository.MenuItemRepository;
import com.food_ordering_backend.repository.OrderRepository;
import com.food_ordering_backend.repository.RestaurantRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class OrderService {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private MenuItemRepository menuItemRepository;

    @Autowired
    private UserService userService;

    @Transactional
    public OrderResponse createOrder(OrderRequest request) {

        User currentUser = userService.getCurrentUser();

        Restaurant restaurant = restaurantRepository.findById(request.getRestaurantId())
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant", "id", request.getRestaurantId()));

        if (!restaurant.getIsActive()) {
            throw new BadRequestException("Restaurant is not active");
        }

        // CREATE ORDER (no builder)
        Order order = new Order();
        order.setUser(currentUser);
        order.setRestaurant(restaurant);
        order.setDeliveryAddress(request.getDeliveryAddress());
        order.setSpecialInstructions(request.getSpecialInstructions());
        order.setStatus(OrderStatus.PENDING);
        order.setTotalAmount(BigDecimal.ZERO);

        BigDecimal totalAmount = BigDecimal.ZERO;
        List<OrderItem> orderItems = new ArrayList<>();

        for (OrderItemRequest itemRequest : request.getItems()) {

            MenuItem menuItem = menuItemRepository.findById(itemRequest.getMenuItemId())
                    .orElseThrow(() -> new ResourceNotFoundException("MenuItem", "id", itemRequest.getMenuItemId()));

            if (!menuItem.getIsAvailable()) {
                throw new BadRequestException("Menu item " + menuItem.getName() + " is not available");
            }

            if (!menuItem.getRestaurant().getId().equals(request.getRestaurantId())) {
                throw new BadRequestException("All items must be from the same restaurant");
            }

            BigDecimal itemTotal =
                    menuItem.getPrice().multiply(BigDecimal.valueOf(itemRequest.getQuantity()));

            totalAmount = totalAmount.add(itemTotal);

            // CREATE ORDER ITEM (no builder)
            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setMenuItem(menuItem);
            orderItem.setQuantity(itemRequest.getQuantity());
            orderItem.setPrice(menuItem.getPrice());

            orderItems.add(orderItem);
        }

        order.setTotalAmount(totalAmount);
        order.setOrderItems(orderItems);

        Order savedOrder = orderRepository.save(order);

        return mapToOrderResponse(savedOrder);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getMyOrders() {
        User currentUser = userService.getCurrentUser();
        return orderRepository.findByUserIdOrderByOrderDateDesc(currentUser.getId())
                .stream()
                .map(this::mapToOrderResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long orderId) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "id", orderId));

        User currentUser = userService.getCurrentUser();

        boolean isOwner = order.getUser().getId().equals(currentUser.getId());
        boolean isRestaurantOwner = order.getRestaurant().getOwner().getId().equals(currentUser.getId());

        if (!isOwner && !isRestaurantOwner) {
            throw new UnauthorizedException("You don't have permission to view this order");
        }

        return mapToOrderResponse(order);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getRestaurantOrders(Long restaurantId) {

        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant", "id", restaurantId));

        User currentUser = userService.getCurrentUser();

        if (!restaurant.getOwner().getId().equals(currentUser.getId())) {
            throw new UnauthorizedException("You can only view orders for your own restaurants");
        }

        return orderRepository.findByRestaurantIdOrderByOrderDateDesc(restaurantId)
                .stream()
                .map(this::mapToOrderResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getRestaurantOrdersByStatus(Long restaurantId, OrderStatus status) {

        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant", "id", restaurantId));

        User currentUser = userService.getCurrentUser();

        if (!restaurant.getOwner().getId().equals(currentUser.getId())) {
            throw new UnauthorizedException("You can only view orders for your own restaurants");
        }

        return orderRepository.findByRestaurantIdAndStatus(restaurantId, status)
                .stream()
                .map(this::mapToOrderResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public OrderResponse updateOrderStatus(Long orderId, OrderStatus newStatus) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "id", orderId));

        User currentUser = userService.getCurrentUser();

        if (!order.getRestaurant().getOwner().getId().equals(currentUser.getId())) {
            throw new UnauthorizedException("Only restaurant owner can update order status");
        }

        validateStatusTransition(order.getStatus(), newStatus);

        order.setStatus(newStatus);

        Order updatedOrder = orderRepository.save(order);

        return mapToOrderResponse(updatedOrder);
    }

    @Transactional
    public OrderResponse cancelOrder(Long orderId) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "id", orderId));

        User currentUser = userService.getCurrentUser();

        if (!order.getUser().getId().equals(currentUser.getId())) {
            throw new UnauthorizedException("You can only cancel your own orders");
        }

        if (order.getStatus() != OrderStatus.PENDING &&
            order.getStatus() != OrderStatus.CONFIRMED) {
            throw new BadRequestException("Order cannot be cancelled at this stage");
        }

        order.setStatus(OrderStatus.CANCELLED);

        Order cancelledOrder = orderRepository.save(order);

        return mapToOrderResponse(cancelledOrder);
    }

    private void validateStatusTransition(OrderStatus current, OrderStatus next) {

        switch (current) {
            case PENDING -> {
                if (next != OrderStatus.CONFIRMED && next != OrderStatus.CANCELLED)
                    throw new BadRequestException("Invalid transition from PENDING");
            }
            case CONFIRMED -> {
                if (next != OrderStatus.PREPARING && next != OrderStatus.CANCELLED)
                    throw new BadRequestException("Invalid transition from CONFIRMED");
            }
            case PREPARING -> {
                if (next != OrderStatus.OUT_FOR_DELIVERY && next != OrderStatus.CANCELLED)
                    throw new BadRequestException("Invalid transition from PREPARING");
            }
            case OUT_FOR_DELIVERY -> {
                if (next != OrderStatus.DELIVERED)
                    throw new BadRequestException("Invalid transition from OUT_FOR_DELIVERY");
            }
            case DELIVERED, CANCELLED ->
                    throw new BadRequestException("Cannot change completed or cancelled orders");
        }
    }

    private OrderResponse mapToOrderResponse(Order order) {

        List<OrderItemResponse> items = order.getOrderItems()
                .stream()
                .map(this::mapToOrderItemResponse)
                .collect(Collectors.toList());

        OrderResponse response = new OrderResponse();
        response.setId(order.getId());
        response.setUserId(order.getUser().getId());
        response.setUserName(order.getUser().getFullName());
        response.setRestaurantId(order.getRestaurant().getId());
        response.setRestaurantName(order.getRestaurant().getName());
        response.setTotalAmount(order.getTotalAmount());
        response.setStatus(order.getStatus());
        response.setDeliveryAddress(order.getDeliveryAddress());
        response.setSpecialInstructions(order.getSpecialInstructions());
        response.setOrderDate(order.getOrderDate());
        response.setUpdatedAt(order.getUpdatedAt());
        response.setItems(items);

        return response;
    }

    private OrderItemResponse mapToOrderItemResponse(OrderItem orderItem) {

        BigDecimal subtotal =
                orderItem.getPrice().multiply(BigDecimal.valueOf(orderItem.getQuantity()));

        OrderItemResponse response = new OrderItemResponse();
        response.setId(orderItem.getId());
        response.setMenuItemId(orderItem.getMenuItem().getId());
        response.setMenuItemName(orderItem.getMenuItem().getName());
        response.setMenuItemImage(orderItem.getMenuItem().getImageUrl());
        response.setQuantity(orderItem.getQuantity());
        response.setPrice(orderItem.getPrice());
        response.setSubtotal(subtotal);

        return response;
    }
}