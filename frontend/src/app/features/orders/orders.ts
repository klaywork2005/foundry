import { computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute } from '@angular/router';

export const orders = [
  {
    "id": "1050",
    "store": "Shopify",
    "reference": "2062",
    "customer": "Nora Reed",
    "item": "Cable clips × 6",
    "status": "Needs review",
    "shipBy": "Dec 21",
    "total": "$18.00"
  },
  {
    "id": "1049",
    "store": "eBay",
    "reference": "35-1908",
    "customer": "Jordan Lee",
    "item": "Camera mount",
    "status": "Queued",
    "shipBy": "Dec 21",
    "total": "$32.00"
  },
  {
    "id": "1048",
    "store": "Etsy",
    "reference": "7821048",
    "customer": "Sample Customer",
    "item": "Ribbed planter + 1",
    "status": "Printing",
    "shipBy": "Dec 22",
    "total": "$66.00"
  },
  {
    "id": "1047",
    "store": "Shopify",
    "reference": "2061",
    "customer": "Sam Patel",
    "item": "Desk organizer",
    "status": "Ready to ship",
    "shipBy": "Dec 22",
    "total": "$42.00"
  },
  {
    "id": "1046",
    "store": "Etsy",
    "reference": "7821046",
    "customer": "Avery Park",
    "item": "Mini vase × 3",
    "status": "Queued",
    "shipBy": "Dec 23",
    "total": "$54.00"
  },
  {
    "id": "1045",
    "store": "eBay",
    "reference": "35-1907",
    "customer": "Sample Customer",
    "item": "Headphone stand",
    "status": "Shipped",
    "shipBy": "Dec 20",
    "total": "$38.00"
  }
];

export function injectCurrentOrder() {
  const params = toSignal(inject(ActivatedRoute).paramMap, { requireSync: true });
  return computed(() => orders.find(order => order.id === params().get('id')));
}
