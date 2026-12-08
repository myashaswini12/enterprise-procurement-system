package com.vidzai.procurement.model;

/** CREATED -> SENT -> PARTIALLY_RECEIVED -> COMPLETED  (or CANCELLED before anything is received). */
public enum PurchaseOrderStatus { CREATED, SENT, PARTIALLY_RECEIVED, COMPLETED, CANCELLED }
