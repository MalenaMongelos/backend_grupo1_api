package com.tpo_api.haversack.model;

import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "detalle_pedido")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle")
    private Long id;

    @JsonBackReference
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_pedido", nullable = false)
    private Order pedido;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_item", nullable = false)
    @JsonIgnoreProperties({"variants", "category", "images", "tags"})
    private Product product;

    @Column(name = "cantidad", nullable = false)
    private Integer cantidad;

    @Column(name = "precio_unidad", nullable = false)
    private Double precioUnitario;

    private Long variantId;

    private String sku;

    private String color;

    private String size;

    @Transient
    public String getProductId() {
        return product != null ? product.getId() : null;
    }

    @Transient
    public String getName() {
        return product != null ? product.getName() : null;
    }

    @Transient
    public Double getPrecio() {
        return precioUnitario;
    }
}
