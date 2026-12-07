package com.example.demo.service;

import com.example.demo.dto.CommandeDto.CommandeItemRequest;
import com.example.demo.dto.CommandeDto.CommandeItemResponse;
import com.example.demo.dto.CommandeDto.CommandeResponse;
import com.example.demo.dto.CommandeDto.CreateCommandeRequest;
import com.example.demo.entity.Client;
import com.example.demo.entity.Commande;
import com.example.demo.entity.CommandeItem;
import com.example.demo.entity.CommandeStatus;
import com.example.demo.entity.Product;
import com.example.demo.exception.auth.ManagerNotAuthorizedException;
import com.example.demo.exception.commande.CommandeCancellationException;
import com.example.demo.exception.product.InsufficientStockException;
import com.example.demo.exception.product.ProductNotFoundException;
import com.example.demo.exception.product.ProductUnavailableException;
import com.example.demo.repository.ClientRepository;
import com.example.demo.repository.CommandeRepository;
import com.example.demo.repository.ProductRepository;
import com.example.demo.service.TokenService.TokenPayload;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CommandeService {

    private static final Set<CommandeStatus> STOCK_RESTOCKABLE_STATUSES = EnumSet.of(CommandeStatus.PENDING,
            CommandeStatus.CONFIRMED);

    private final ClientRepository clientRepository;
    private final ProductRepository productRepository;
    private final CommandeRepository commandeRepository;
    private final TokenService tokenService;

    @Transactional
    public CommandeResponse createCommande(String token, CreateCommandeRequest request) {
        Client client = authenticateClientFromToken(token);
        Map<UUID, Integer> requestedQuantities = aggregateQuantities(request.items());

        Commande commande = new Commande(client, CommandeStatus.CONFIRMED, BigDecimal.ZERO);
        BigDecimal serverTotalAmount = BigDecimal.ZERO;

        for (Map.Entry<UUID, Integer> entry : requestedQuantities.entrySet()) {
            UUID productId = entry.getKey();
            int requestedQty = entry.getValue();

            Product product = productRepository.findByIdForUpdate(productId)
                    .orElseThrow(() -> new ProductNotFoundException(productId));

            validateProductAvailability(product, requestedQty);

            product.setStockQuantity(product.getStockQuantity() - requestedQty);

            BigDecimal unitPrice = normalizeMoney(product.getPrice());
            BigDecimal lineTotal = normalizeMoney(unitPrice.multiply(BigDecimal.valueOf(requestedQty)));
            serverTotalAmount = normalizeMoney(serverTotalAmount.add(lineTotal));

            CommandeItem item = new CommandeItem();
            item.setCommande(commande);
            item.setProduct(product);
            item.setQuantity(requestedQty);
            item.setUnitPrice(unitPrice);
            commande.getItems().add(item);
        }

        commande.setTotalAmount(serverTotalAmount);
        Commande savedCommande = commandeRepository.save(commande);

        return toCommandeResponse(savedCommande);
    }

    @Transactional(readOnly = true)
    public List<CommandeResponse> getMyCommandes(String token) {
        Client client = authenticateClientFromToken(token);
        return commandeRepository.findAllByClientIdOrderByCreatedAtDesc(client.getId())
                .stream()
                .map(this::toCommandeResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CommandeResponse getCommandeById(String token, UUID commandeId) {
        Client client = authenticateClientFromToken(token);
        Commande commande = findOwnedCommande(commandeId, client.getId());
        return toCommandeResponse(commande);
    }

    @Transactional
    public CommandeResponse transitionStatus(String token, UUID commandeId, CommandeStatus targetStatus) {
        TokenPayload payload = tokenService.verifyAndParse(token);
        Commande commande = commandeRepository.findWithItemsById(commandeId)
                .orElseThrow(() -> new CommandeCancellationException("Commande introuvable : " + commandeId));

        validateActorForTransition(payload, commande, targetStatus);

        CommandeStatus currentStatus = commande.getStatus();
        validateTransition(currentStatus, targetStatus);

        if (targetStatus == CommandeStatus.CANCELLED && STOCK_RESTOCKABLE_STATUSES.contains(currentStatus)) {
            restoreStock(commande);
        }

        commande.setStatus(targetStatus);
        Commande saved = commandeRepository.save(commande);
        return toCommandeResponse(saved);
    }

    @Transactional
    public CommandeResponse cancelCommande(String token, UUID commandeId) {
        return transitionStatus(token, commandeId, CommandeStatus.CANCELLED);
    }

    private void validateActorForTransition(TokenPayload payload, Commande commande, CommandeStatus targetStatus) {
        if ("CLIENT".equalsIgnoreCase(payload.role())) {
            if (!commande.getClient().getId().equals(payload.userId())) {
                throw new ManagerNotAuthorizedException("Vous n'êtes pas le propriétaire de cette commande");
            }
            if (targetStatus != CommandeStatus.CANCELLED) {
                throw new ManagerNotAuthorizedException(
                        "Un client ne peut que demander l'annulation de sa commande");
            }
            return;
        }

        if (!"MANAGER".equalsIgnoreCase(payload.role())) {
            throw new ManagerNotAuthorizedException("Rôle non autorisé pour cette transition");
        }
    }

    private void validateTransition(CommandeStatus current, CommandeStatus target) {
        boolean allowed = switch (current) {
            case PENDING -> target == CommandeStatus.CONFIRMED || target == CommandeStatus.CANCELLED;
            case CONFIRMED -> target == CommandeStatus.CANCELLED;
            case CANCELLED -> false;
        };

        if (!allowed) {
            throw new CommandeCancellationException(
                    "Transition de statut invalide : " + current + " -> " + target);
        }
    }

    private void restoreStock(Commande commande) {
        for (CommandeItem item : commande.getItems()) {
            UUID productId = item.getProduct().getId();
            Product product = productRepository.findByIdForUpdate(productId)
                    .orElseThrow(() -> new ProductNotFoundException(productId));

            int currentStock = product.getStockQuantity() != null ? product.getStockQuantity() : 0;
            product.setStockQuantity(currentStock + item.getQuantity());
        }
    }

    private Commande findOwnedCommande(UUID commandeId, UUID clientId) {
        Commande commande = commandeRepository.findWithItemsById(commandeId)
                .orElseThrow(() -> new CommandeCancellationException("Commande introuvable : " + commandeId));

        if (!commande.getClient().getId().equals(clientId)) {
            throw new ManagerNotAuthorizedException("Vous n'êtes pas le propriétaire de cette commande");
        }
        return commande;
    }

    private BigDecimal normalizeMoney(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private void validateProductAvailability(Product product, int requestedQty) {
        if (!Boolean.TRUE.equals(product.getActive())) {
            throw new ProductUnavailableException(product.getId(), product.getName());
        }
        int currentStock = product.getStockQuantity() != null ? product.getStockQuantity() : 0;
        if (currentStock < requestedQty) {
            throw new InsufficientStockException(
                    product.getId(),
                    product.getName(),
                    requestedQty,
                    currentStock);
        }
    }

    private Map<UUID, Integer> aggregateQuantities(List<CommandeItemRequest> items) {
        Map<UUID, Integer> aggregated = new LinkedHashMap<>();
        for (CommandeItemRequest item : items) {
            int qty = item.quantity() != null ? item.quantity() : 0;
            aggregated.merge(item.productId(), qty, (a, b) -> (a == null ? 0 : a) + (b == null ? 0 : b));
        }
        return aggregated;
    }

    private Client authenticateClientFromToken(String token) {
        TokenPayload payload = tokenService.verifyAndParse(token);
        if (!"CLIENT".equalsIgnoreCase(payload.role())) {
            throw new ManagerNotAuthorizedException(
                    "Accès réservé aux comptes CLIENT (rôle actuel : " + payload.role() + ")");
        }
        return clientRepository.findById(payload.userId())
                .orElseThrow(() -> new ManagerNotAuthorizedException("Compte client introuvable"));
    }

    private CommandeResponse toCommandeResponse(Commande commande) {
        List<CommandeItemResponse> itemResponses = new ArrayList<>();
        for (CommandeItem item : commande.getItems()) {
            BigDecimal subTotal = normalizeMoney(
                    item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            itemResponses.add(new CommandeItemResponse(
                    item.getProduct().getId(),
                    item.getProduct().getName(),
                    item.getQuantity(),
                    item.getUnitPrice(),
                    subTotal));
        }

        return new CommandeResponse(
                commande.getId(),
                commande.getClient().getId(),
                commande.getStatus(),
                commande.getTotalAmount(),
                itemResponses,
                commande.getCreatedAt());
    }
}