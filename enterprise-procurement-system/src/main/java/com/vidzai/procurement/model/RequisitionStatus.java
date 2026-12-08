package com.vidzai.procurement.model;

/** Life of a purchase requisition: DRAFT -> PENDING_APPROVAL -> APPROVED or REJECTED. */
public enum RequisitionStatus { DRAFT, PENDING_APPROVAL, APPROVED, REJECTED }
