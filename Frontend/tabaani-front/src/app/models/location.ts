export interface Vehicule {
  id: number;
  make: string;
  model: string;
  registrationNumber: string;
  seatingCapacity: number;
  city: string;
  pricePerDay: number;
  depositAmount: number;
  status: string;
}

export type NouveauVehicule = Omit<Vehicule, 'id' | 'status'>;

export interface Reservation {
  id: number;
  vehicleId: number;
  pickupDateTime: string;
  returnDateTime: string;
  totalAmount: number;
  depositAmount: number;
  status: string;
}

export interface Notification {
  id: number;
  title: string;
  message: string;
  status: 'READ' | 'UNREAD';
  createdAt: string;
}
