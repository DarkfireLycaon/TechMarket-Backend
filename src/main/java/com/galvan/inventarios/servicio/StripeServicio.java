package com.galvan.inventarios.servicio;

import com.stripe.Stripe;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.StripeObject;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.net.Webhook;
import com.stripe.param.checkout.SessionCreateParams;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

@Service
public class StripeServicio {

    private static final String CHECKOUT_COMPLETED = "checkout.session.completed";
    private static final String CHECKOUT_ASYNC_PAYMENT_SUCCEEDED = "checkout.session.async_payment_succeeded";

    @Value("${stripe.api.key}")
    private String apiKey;

    @Value("${stripe.webhook.secret}")
    private String webhookSecret;

    @Value("${stripe.frontend-url}")
    private String frontendUrl;

    public Session crearSesionCheckout(Double total, Long pedidoId) throws StripeException {
        return crearSesionCheckout(total, pedidoId, null);
    }

    public Session crearSesionCheckout(Double total, Long pedidoId, String emailCliente) throws StripeException {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("Falta configurar STRIPE_API_KEY");
        }

        long importeCentimos = convertirACentimos(total);
        if (importeCentimos <= 0) {
            throw new IllegalArgumentException("El importe del pedido debe ser mayor que cero");
        }

        Stripe.apiKey = apiKey;
        String urlBase = frontendUrl.replaceAll("/+$", "");
        SessionCreateParams.Builder paramsBuilder = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setClientReferenceId(pedidoId.toString())
                .putMetadata("pedidoId", pedidoId.toString())
                .setSuccessUrl(urlBase + "/pago-exito?pedidoId=" + pedidoId
                        + "&session_id={CHECKOUT_SESSION_ID}")
                .setCancelUrl(urlBase + "/pago-cancelado?pedidoId=" + pedidoId)
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency("eur")
                                .setUnitAmount(importeCentimos)
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName("Pedido #" + pedidoId)
                                        .build())
                                .build())
                        .build());
        if (emailCliente != null && !emailCliente.isBlank()) {
            paramsBuilder.setCustomerEmail(emailCliente);
        }
        SessionCreateParams params = paramsBuilder.build();

        RequestOptions requestOptions = RequestOptions.builder()
                .setIdempotencyKey("pedido-" + pedidoId)
                .build();
        return Session.create(params, requestOptions);
    }

    public Optional<PagoConfirmado> verificarWebhook(String payload, String signature)
            throws SignatureVerificationException {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new IllegalStateException("Falta configurar STRIPE_WEBHOOK_SECRET");
        }

        Event event = Webhook.constructEvent(payload, signature, webhookSecret);
        if (!CHECKOUT_COMPLETED.equals(event.getType())
                && !CHECKOUT_ASYNC_PAYMENT_SUCCEEDED.equals(event.getType())) {
            return Optional.empty();
        }

        StripeObject stripeObject = event.getDataObjectDeserializer().getObject()
                .orElseThrow(() -> new IllegalArgumentException("No se pudo leer la sesión del evento de Stripe"));
        if (!(stripeObject instanceof Session session)) {
            throw new IllegalArgumentException("El evento de Stripe no contiene una sesión de Checkout");
        }
        if (!"paid".equals(session.getPaymentStatus())) {
            return Optional.empty();
        }
        if (session.getMetadata() == null || session.getMetadata().get("pedidoId") == null) {
            throw new IllegalArgumentException("La sesión de Stripe no contiene el identificador del pedido");
        }

        return Optional.of(new PagoConfirmado(
                Long.valueOf(session.getMetadata().get("pedidoId")),
                session.getAmountTotal(),
                session.getCurrency()));
    }

    public static long convertirACentimos(Double total) {
        if (total == null || !Double.isFinite(total)) {
            throw new IllegalArgumentException("El importe del pedido no es válido");
        }
        return BigDecimal.valueOf(total)
                .setScale(2, RoundingMode.HALF_UP)
                .movePointRight(2)
                .longValueExact();
    }

    public record PagoConfirmado(Long pedidoId, Long importeCentimos, String moneda) {}
}
