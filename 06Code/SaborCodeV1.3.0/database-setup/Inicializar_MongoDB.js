const sabor = db.getSiblingDB("SaborCode");
const collections = ["ingredients", "recipes", "inventoryMovements", "kitchenOrders", "waiterCalls", "counters", "orders", "tables", "users", "dishes", "drinks", "chickenPieces", "extraPortions", "sides", "salesReports"];
for (const name of collections) {
  if (!sabor.getCollectionNames().includes(name)) sabor.createCollection(name);
}
sabor.orders.createIndex({ tableNumber: 1, active: 1, paid: 1, customerToken: 1 });
sabor.orders.createIndex({ paid: 1, paidAt: 1 });
sabor.kitchenOrders.createIndex({ orderId: 1, state: 1 });
sabor.inventoryMovements.createIndex({ ingredient: 1, date: 1 });
sabor.inventoryMovements.createIndex({ date: 1 });
sabor.waiterCalls.createIndex({ orderId: 1, state: 1 });
sabor.salesReports.createIndex({ createdAt: -1 });
for (const name of ["dishes", "drinks", "chickenPieces", "extraPortions", "sides", "ingredients"]) {
  sabor.getCollection(name).createIndex({ nameKey: 1 }, { unique: true, partialFilterExpression: { nameKey: { $exists: true } } });
}
print("15 colecciones e índices preparados. Abra SaborCode para crear el primer administrador con contraseña propia.");
