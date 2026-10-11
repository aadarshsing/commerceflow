package com.cart.service.implementation;


import com.cart.dto.cart.CartItemResponseDto;
import com.cart.dto.cart.CartResponseDto;
import com.cart.dto.cart.CreateCartItemDto;
import com.cart.dto.cart.UpdateCartItemDto;
import com.cart.dto.catalog.ProductResponseDto;
import com.cart.dto.inventory.InventoryResponseDto;
import com.cart.entity.Cart;
import com.cart.entity.CartItem;
import com.cart.entity.enums.CartStatus;
import com.cart.entity.enums.ProductStatus;
import com.cart.exception.ResourceNotActiveException;
import com.cart.exception.ResourceNotAvailableException;
import com.cart.exception.ResourceNotFoundException;
import com.cart.mapper.CartItemMapper;
import com.cart.mapper.CartMapper;
import com.cart.repository.CartItemRepository;
import com.cart.repository.CartRepository;
import com.cart.service.ICartItemService;
import com.cart.service.client.CatalogFeignClient;
import com.cart.service.client.InventoryFeignClient;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CartItemServiceImpl implements ICartItemService {

    private final Logger logger = LoggerFactory.getLogger(CartItemServiceImpl.class);

    private final CartItemRepository cartItemRepository;
    private final CartRepository cartRepository;
    private final CatalogFeignClient catalogFeignClient;
    private final InventoryFeignClient inventoryFeignClient;


    @Override
    public void createCartItem(Long cartId, CreateCartItemDto createCartItemDto, String correlationId) {
        logger.info(
                "Inside Cart Service: Creating cart item, cartId={}, productId={}, quantity={}, correlationId={}",
                cartId,
                createCartItemDto.productId(),
                createCartItemDto.quantity(),
                correlationId
        );
        Cart cart = cartRepository.findById(cartId).orElseThrow(

                ()->{
                    logger.warn(
                            "Inside Cart Service: Cart not found, cartId={}, correlationId={}",
                            cartId,
                            correlationId
                    );
                    return new ResourceNotFoundException("Cart", "cartId", cartId.toString());
                }

        );
        if(!cart.getCartStatus().equals(CartStatus.ACTIVE)){
            logger.warn(
                    "Inside Cart Service: Cart is not active, cartId={}, cartStatus={}, correlationId={}",
                    cartId,
                    cart.getCartStatus(),
                    correlationId
            );

            throw new ResourceNotActiveException("Cart","CartId",cartId.toString());
        }
        ProductResponseDto product = catalogFeignClient.getProductById(createCartItemDto.productId(),correlationId).getBody();
        if(product == null){
            logger.warn(
                    "Inside Cart Service: Product not found, productId={}, cartId={}, correlationId={}",
                    createCartItemDto.productId(),
                    cartId,
                    correlationId
            );
            throw new ResourceNotFoundException("Product","productId",createCartItemDto.productId().toString());
        }
        if(product.status().equals(ProductStatus.INACTIVE)){
            logger.warn(
                    "Inside Cart Service: Product not found, productId={}, cartId={}, correlationId={}",
                    createCartItemDto.productId(),
                    cartId,
                    correlationId
            );
            throw  new ResourceNotActiveException("Product","productId",createCartItemDto.productId().toString());
        }

        Optional<CartItem> cartItem = cartItemRepository.findByProductIdAndCart(createCartItemDto.productId(),cartId);
        if(cartItem.isPresent()){
            int quantity = cartItem.get().getQuantity()  + createCartItemDto.quantity();

            InventoryResponseDto inventoryResponseDto = inventoryFeignClient.getInventory(createCartItemDto.productId(),correlationId).getBody();
            int availableQuantity = inventoryResponseDto != null ? inventoryResponseDto.availableQuantity() : 0;

            if(quantity > availableQuantity){
                logger.warn(
                        "Inside Cart Service: Insufficient inventory, productId={}, requestedQuantity={}, availableQuantity={}, cartId={}, correlationId={}",
                        createCartItemDto.productId(),
                        createCartItemDto.quantity(),
                        availableQuantity,
                        cartId,
                        correlationId
                );
                throw new ResourceNotAvailableException("Inventory","availableQuantity",String.valueOf(availableQuantity));
            }
            cartItem.get().setQuantity(quantity);
            cartItemRepository.save(cartItem.get());
            logger.info(
                    "Inside Cart Service: Existing cart item quantity updated, cartId={}, productId={}, updatedQuantity={}, correlationId={}",
                    cartId,
                    createCartItemDto.productId(),
                    quantity,
                    correlationId
            );
        }
        else{
            CartItem cartItem1 = CartItemMapper.cartItemDtoToCartMapper(new CartItem(),createCartItemDto);
            cartItem1.setCart(cart);
            cartItem1.setProductId(createCartItemDto.productId());
            cartItem1.setUnitPrice(product.price());
            cartItemRepository.save(cartItem1);
            logger.info(
                    "Inside Cart Service: New cart item created successfully, cartId={}, productId={}, quantity={}, correlationId={}",
                    cartId,
                    createCartItemDto.productId(),
                    createCartItemDto.quantity(),
                    correlationId
            );
        }
    }

    @Override
    public void createBulkCartItem(Long cartId, List<CreateCartItemDto> createCartItemDtoList, String correlationId) {
        logger.info(
                "Inside Cart Service: Creating bulk cart items, cartId={}, itemCount={}, correlationId={}",
                cartId,
                createCartItemDtoList.size(),
                correlationId
        );
        for(int i = 0;i<createCartItemDtoList.size();i++){
            CreateCartItemDto cartItemDto = createCartItemDtoList.get(i);
            String itemCorrelationId = correlationId + "_" + i;

            logger.info(
                    "Inside Cart Service: Processing bulk cart item, cartId={}, productId={}, itemIndex={}, correlationId={}",
                    cartId,
                    cartItemDto.productId(),
                    i,
                    itemCorrelationId
            );
            createCartItem(cartId, cartItemDto,itemCorrelationId);
        }
        logger.info(
                "Inside Cart Service: Bulk cart items created successfully, cartId={}, itemCount={}, correlationId={}",
                cartId,
                createCartItemDtoList.size(),
                correlationId
        );

    }

    @Override
    public CartResponseDto getCart(Long cartId, String correlationId) {
        logger.info(
                "Inside Cart Service: Fetching cart, cartId={}, correlationId={}",
                cartId,
                correlationId
        );
        Cart cart = cartRepository.findById(cartId).orElseThrow(
                () -> {
                    logger.warn(
                            "Inside Cart Service: Cart not found, cartId={}, correlationId={}",
                            cartId,
                            correlationId
                    );

                    return new ResourceNotFoundException(
                            "Cart", "cartId", cartId.toString()
                    );
                });
        CartResponseDto cartResponseDto = CartMapper.CartToDtoMapper(cart);
        List<CartItemResponseDto> cartItemList = new ArrayList<>();
        for(CartItem cartItem : cart.getItems()){
            ProductResponseDto product = catalogFeignClient.getProductById(cartItem.getProductId(),correlationId ).getBody();
            if(product == null){
                logger.warn(
                        "Inside Cart Service: Product not found while fetching cart, cartId={}, productId={}, correlationId={}",
                        cartId,
                        cartItem.getProductId(),
                        correlationId
                );

                throw new ResourceNotFoundException("Product","productId",cartItem.getProductId().toString());
            }
            CartItemResponseDto cartItemResponseDto = CartItemMapper.cartItemToDtoMapper(cartItem);
            cartItemResponseDto.setProductResponseDto(product);
            cartItemList.add(cartItemResponseDto);

        }
        cartResponseDto.setItems(cartItemList);
        logger.info(
                "Inside Cart Service: Cart fetched successfully, cartId={}, itemCount={}, correlationId={}",
                cartId,
                cartItemList.size(),
                correlationId
        );
        return cartResponseDto;

    }

    @Override
    public CartResponseDto updateCartItem(Long cartId, Long itemId, UpdateCartItemDto cartItemDto, String correlationId) {
        logger.info(
                "Inside Cart Service: Updating cart item, cartId={}, itemId={}, correlationId={}",
                cartId,
                itemId,
                correlationId
        );

        Cart cart = cartRepository.findById(cartId).orElseThrow(
                ()->{
                    logger.warn(
                            "Inside Cart Service: Cart not found for item update, cartId={}, itemId={}, correlationId={}",
                            cartId,
                            itemId,
                            correlationId
                    );
                    return new ResourceNotFoundException("Cart", "cartId", cartId.toString());
                }

        );
        if(cart.getCartStatus().equals(CartStatus.ACTIVE)){
            CartItem cartItem = cartItemRepository.findByIdAndCart(itemId,cartId).orElseThrow(
                    ()->{
                        logger.warn(
                                "Inside Cart Service: Cart item not found, cartId={}, itemId={}, correlationId={}",
                                cartId,
                                itemId,
                                correlationId
                        );

                        return new ResourceNotFoundException("CartItem","itemId",itemId.toString());
                    }
            );
            CartItemMapper.updateCartItemDtoToCartMapper(cartItem, cartItemDto);
            cartItemRepository.save(cartItem);
            CartResponseDto cartResponseDto =  CartMapper.CartToDtoMapper(cart);
            List<CartItemResponseDto> cartItemList = new ArrayList<>();

            ProductResponseDto product = catalogFeignClient.getProductById(cartItem.getProductId(),correlationId).getBody();
            if(product == null){
                logger.warn(
                        "Inside Cart Service: Product not found while updating cart item, cartId={}, itemId={}, productId={}, correlationId={}",
                        cartId,
                        itemId,
                        cartItem.getProductId(),
                        correlationId
                );
                throw new ResourceNotFoundException("Product","productId",cartItem.getProductId().toString());
            }
            CartItemResponseDto cartItemResponseDto = CartItemMapper.cartItemToDtoMapper(cartItem);
            cartItemResponseDto.setProductResponseDto(product);
            cartItemList.add(cartItemResponseDto);
            cartResponseDto.setItems(cartItemList);
            logger.warn(
                    "Inside Cart Service: Product not found while updating cart item, cartId={}, itemId={}, productId={}, correlationId={}",
                    cartId,
                    itemId,
                    cartItem.getProductId(),
                    correlationId
            );
            return cartResponseDto;
        }
        else {
            logger.warn(
                    "Inside Cart Service: Cannot update item because cart is not active, cartId={}, cartStatus={}, correlationId={}",
                    cartId,
                    cart.getCartStatus(),
                    correlationId
            );
            throw new ResourceNotActiveException("Cart","CartId",cartId.toString());
        }

    }

    @Override
    public void deleteCartItem(Long cartId, Long itemId, String correlationId) {
        logger.info(
                "Inside Cart Service: Deleting cart item, cartId={}, itemId={}, correlationId={}",
                cartId,
                itemId,
                correlationId
        );

        Cart cart = cartRepository.findById(cartId).orElseThrow(() -> {
            logger.warn(
                    "Inside Cart Service: Cart not found for item deletion, cartId={}, itemId={}, correlationId={}",
                    cartId,
                    itemId,
                    correlationId
            );

            return new ResourceNotFoundException(
                    "Cart", "cartId", cartId.toString()
            );
        });

        if (cart.getCartStatus().equals(CartStatus.ACTIVE)) {

            CartItem cartItem = cartItemRepository.findByIdAndCart(itemId, cartId)
                    .orElseThrow(() -> {
                        logger.warn(
                                "Inside Cart Service: Cart item not found, cartId={}, itemId={}, correlationId={}",
                                cartId,
                                itemId,
                                correlationId
                        );

                        return new ResourceNotFoundException(
                                "CartItem",
                                "itemId & cartId",
                                itemId + " " + cartId
                        );
                    });

            cartItemRepository.deleteById(itemId);

            logger.info(
                    "Inside Cart Service: Cart item deleted successfully, cartId={}, itemId={}, productId={}, correlationId={}",
                    cartId,
                    itemId,
                    cartItem.getProductId(),
                    correlationId
            );

        } else {
            logger.warn(
                    "Inside Cart Service: Cannot delete item because cart is not active, cartId={}, cartStatus={}, correlationId={}",
                    cartId,
                    cart.getCartStatus(),
                    correlationId
            );

            throw new ResourceNotActiveException(
                    "Cart", "CartId", cartId.toString()
            );
        }
    }


}
