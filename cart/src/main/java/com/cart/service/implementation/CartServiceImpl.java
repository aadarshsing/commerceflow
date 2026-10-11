package com.cart.service.implementation;

import com.cart.dto.cart.CartItemResponseDto;
import com.cart.dto.cart.CartResponseDto;
import com.cart.dto.cart.CreateCartDto;
import com.cart.dto.cart.ResponseDto;
import com.cart.dto.catalog.ProductResponseDto;
import com.cart.entity.Cart;
import com.cart.entity.CartItem;
import com.cart.entity.enums.CartStatus;
import com.cart.exception.DuplicateResourceException;
import com.cart.exception.ResourceNotFoundException;
import com.cart.mapper.CartItemMapper;
import com.cart.mapper.CartMapper;
import com.cart.repository.CartRepository;
import com.cart.service.IcartService;
import com.cart.service.client.CatalogFeignClient;
import com.cart.service.client.CustomerFeignClient;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;


@Service
@RequiredArgsConstructor
public class CartServiceImpl implements IcartService {

    Logger logger = LoggerFactory.getLogger(CartServiceImpl.class);

    private final CartRepository cartRepository;
    private final CustomerFeignClient customerFeignClient;
    private final CatalogFeignClient catalogFeignClient;

    @Override
    public void createCart(
            CreateCartDto createCartDto,
            String idempotencyKey,
            String correlationId) {

        logger.info(
                "Inside Cart Service: Creating cart, customerId={}, idempotencyKey={}, correlationId={}",
                createCartDto.customerId(),
                idempotencyKey,
                correlationId
        );

        Optional<Cart> cart = cartRepository.findByCustomerId(createCartDto.customerId());

        if (cart.isPresent() && cart.get().getCartStatus().equals(CartStatus.ACTIVE)) {
            logger.warn(
                    "Inside Cart Service: Active cart already exists for customer, customerId={}, cartId={}, correlationId={}",
                    createCartDto.customerId(),
                    cart.get().getId(),
                    correlationId
            );

            throw new DuplicateResourceException(
                    "Cart is already Created and Active for given customerId "
                            + createCartDto.customerId()
            );
        }

        Cart cartToSave = CartMapper.cartDtoTOCart(createCartDto, new Cart());
        cartToSave.setIdempotencyKey(idempotencyKey);
        cartRepository.save(cartToSave);

        logger.info(
                "Inside Cart Service: Cart created successfully, cartId={}, customerId={}, correlationId={}",
                cartToSave.getId(),
                createCartDto.customerId(),
                correlationId
        );
    }

    @Override
    public CartResponseDto getCart(Long customerId, String correlationId) {

        logger.info(
                "Inside Cart Service: Fetching cart by customerId={}, correlationId={}",
                customerId,
                correlationId
        );

        Cart cart = cartRepository.findByCustomerId(customerId).orElseThrow(() -> {
            logger.warn(
                    "Inside Cart Service: Cart not found for customer, customerId={}, correlationId={}",
                    customerId,
                    correlationId
            );

            return new ResourceNotFoundException(
                    "Cart", "customerId", customerId.toString()
            );
        });

        CartResponseDto cartResponseDto = CartMapper.CartToDtoMapper(cart);
        List<CartItemResponseDto> cartItemList = new ArrayList<>();

        for (CartItem cartItem : cart.getItems()) {
            ProductResponseDto product =
                    catalogFeignClient.getProductById(cartItem.getProductId(),correlationId).getBody();

            if (product == null) {
                logger.warn(
                        "Inside Cart Service: Product not found while fetching cart, customerId={}, cartId={}, productId={}, correlationId={}",
                        customerId,
                        cart.getId(),
                        cartItem.getProductId(),
                        correlationId
                );

                throw new ResourceNotFoundException(
                        "Product", "productId", cartItem.getProductId().toString()
                );
            }

            CartItemResponseDto cartItemResponseDto =
                    CartItemMapper.cartItemToDtoMapper(cartItem);

            cartItemResponseDto.setProductResponseDto(product);
            cartItemList.add(cartItemResponseDto);
        }

        cartResponseDto.setItems(cartItemList);

        logger.info(
                "Inside Cart Service: Cart fetched successfully, customerId={}, cartId={}, itemCount={}, correlationId={}",
                customerId,
                cart.getId(),
                cartItemList.size(),
                correlationId
        );

        return cartResponseDto;
    }
    @Transactional
    @Override
    public ResponseDto deleteCartItems(Long customerId, String correlationId) {

        logger.info(
                "Inside Cart Service: Clearing cart items, customerId={}, correlationId={}",
                customerId,
                correlationId
        );

        Cart cart = cartRepository.findByCustomerId(customerId).orElseThrow(() -> {
            logger.warn(
                    "Inside Cart Service: Cart not found for clearing items, customerId={}, correlationId={}",
                    customerId,
                    correlationId
            );

            return new ResourceNotFoundException(
                    "Cart", "customerId", customerId.toString()
            );
        });

        int itemCount = cart.getItems().size();
        cart.getItems().clear();

        logger.info(
                "Inside Cart Service: Cart items cleared successfully, customerId={}, cartId={}, removedItemCount={}, correlationId={}",
                customerId,
                cart.getId(),
                itemCount,
                correlationId
        );

        return new ResponseDto(
                HttpStatus.OK.toString(),
                "cart deleted Successfully"
        );
    }

    @Transactional
    @Override
    public ResponseDto deleteCart(Long customerId, String correlationId) {

        logger.info(
                "Inside Cart Service: Deleting cart, customerId={}, correlationId={}",
                customerId,
                correlationId
        );

        cartRepository.deleteByCustomerId(customerId);

        logger.info(
                "Inside Cart Service: Cart deletion executed successfully, customerId={}, correlationId={}",
                customerId,
                correlationId
        );

        return new ResponseDto(
                HttpStatus.OK.toString(),
                "cart deleted Successfully"
        );
    }


}
