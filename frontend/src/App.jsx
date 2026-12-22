




import { useEffect, useState } from "react";
import "./App.css";

const API_URL = "http://localhost:8082/api";

function App() {
  const [products, setProducts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [currentOrder, setCurrentOrder] = useState(null);
  const [paymentLoading, setPaymentLoading] = useState(false);
  const [paymentError, setPaymentError] = useState("");
  const [orderLoading, setOrderLoading] = useState(false);
  const [searchOrderId, setSearchOrderId] = useState("");
  const [searchLoading, setSearchLoading] = useState(false);
  const [orders, setOrders] = useState([]);
  const [ordersPage, setOrdersPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalOrders, setTotalOrders] = useState(0);
  const [ordersLoading, setOrdersLoading] = useState(false);
  const [ordersError, setOrdersError] = useState("");
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [sortOrder, setSortOrder] = useState("desc");

  async function fetchProducts() {
    try {
      const response = await fetch(`${API_URL}/products`);
      if (!response.ok) throw new Error(`Failed to fetch products: HTTP ${response.status}`);
      setProducts(await response.json());
      setError("");
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }

  async function fetchOrders(page = 0, sort = sortOrder, status = statusFilter) {
    setOrdersLoading(true);
    setOrdersError("");
    try {
      const params = new URLSearchParams({
        page: String(page), size: "5", sortBy: "createdAt", direction: sort
      });
      if (status !== "ALL") params.set("status", status);
      const response = await fetch(`${API_URL}/orders?${params.toString()}`);
      if (!response.ok) throw new Error(`Failed to fetch orders: HTTP ${response.status}`);
      const data = await response.json();
      setOrders(data.content);
      setOrdersPage(data.number);
      setTotalPages(data.totalPages);
      setTotalOrders(data.totalElements);
    } catch (err) {
      setOrdersError(err.message);
    } finally {
      setOrdersLoading(false);
    }
  }

  useEffect(() => {
    fetchProducts();
    fetchOrders(0);
  }, []);

  async function createOrder(product) {
    const input = prompt(`Enter quantity for ${product.name} (1-${product.stock}):`, "1");
    if (input === null) return;
    const quantity = Number(input);
    if (input.trim() === "" || !Number.isInteger(quantity) || quantity < 1 || quantity > product.stock) {
      alert("Please enter a valid quantity.");
      return;
    }
    setOrderLoading(true);
    setPaymentError("");
    try {
      const response = await fetch(`${API_URL}/orders`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "Idempotency-Key": crypto.randomUUID()
        },
        body: JSON.stringify({ items: [{ productId: product.id, quantity }] })
      });
      if (!response.ok) throw new Error(`Order creation failed: HTTP ${response.status}`);
      const order = await response.json();
      setCurrentOrder(order);
      alert(`Order Created Successfully!\nOrder ID: ${order.orderId}\nTotal Amount: ₹${order.totalAmount}\nStatus: ${order.status}`);
      await fetchProducts();
      await fetchOrders(0);
    } catch (err) {
      setPaymentError(err.message);
      alert(err.message);
    } finally {
      setOrderLoading(false);
    }
  }


  // ==============================
  // 4. PROCESS PAYMENT
  // ==============================


async function processPayment(success) {

  if (!currentOrder || paymentLoading) {
    return;
  }

  setPaymentLoading(true);
  setPaymentError("");

  try {

    // 1. Send payment request to Spring Boot
    const response = await fetch(
      `${API_URL}/orders/${currentOrder.orderId}/payment`,
      {
        method: "POST",
        headers: {
          "Content-Type": "application/json"
        },
        body: JSON.stringify({
          success: success
        })
      }
    );

    if (!response.ok) {
      throw new Error(
        `Payment failed: HTTP ${response.status}`
      );
    }

    // 2. Fetch updated order status
    const orderResponse = await fetch(
      `${API_URL}/orders/${currentOrder.orderId}`
    );

    if (!orderResponse.ok) {
      throw new Error(
        `Failed to refresh order: HTTP ${orderResponse.status}`
      );
    }

    const updatedOrder = await orderResponse.json();

    // 3. Update current order
    setCurrentOrder(updatedOrder);

    // 4. Refresh All Orders Dashboard
    await fetchOrders(ordersPage);

    // 5. Show payment result
    alert(
      `Payment Processed!\n` +
      `Order ID: ${updatedOrder.orderId}\n` +
      `Status: ${updatedOrder.status}`
    );

  } catch (err) {

    setPaymentError(err.message);
    alert(err.message);

  } finally {

    // Always stop payment loading
    setPaymentLoading(false);

  }
}

async function searchOrder() {
  const id = searchOrderId.trim();

  if (!/^[1-9]\d*$/.test(id)) {
    alert("Please enter a valid Order ID.");
    return;
  }

  setSearchLoading(true);
  setPaymentError("");

  try {
    const response = await fetch(
      `${API_URL}/orders/${id}`
    );

    if (response.status === 404) {
      throw new Error("Order not found.");
    }

    if (!response.ok) {
      throw new Error(
        `Search failed: HTTP ${response.status}`
      );
    }

    const order = await response.json();
    setCurrentOrder(order);

  } catch (err) {
    setCurrentOrder(null);
    setPaymentError(err.message);
  } finally {
    setSearchLoading(false);
  }
}


async function cancelOrder() {

  if (!currentOrder) return;

  if (currentOrder.status !== "PENDING_PAYMENT") {
    alert("Only pending orders can be cancelled.");
    return;
  }

  const confirmed = window.confirm(
    `Are you sure you want to cancel Order ${currentOrder.orderId}?`
  );

  if (!confirmed) return;

  try {
    // 1. Cancel order in Spring Boot
    const response = await fetch(
      `${API_URL}/orders/${currentOrder.orderId}/cancel`,
      {
        method: "POST"
      }
    );

    if (!response.ok) {
      throw new Error(
        `Cancellation failed: HTTP ${response.status}`
      );
    }

    // 2. Get updated order details
    const orderResponse = await fetch(
      `${API_URL}/orders/${currentOrder.orderId}`
    );

    if (!orderResponse.ok) {
      throw new Error("Failed to refresh order details");
    }

    const updatedOrder = await orderResponse.json();


    // 3. Update displayed order
    setCurrentOrder(updatedOrder);

    // 4. Refresh product stock
    await fetchProducts();

    // 5. Refresh All Orders Dashboard
    await fetchOrders(ordersPage);

    alert("Order cancelled successfully!");

  } catch (err) {
    alert(err.message);
  }

} // IMPORTANT: Closes cancelOrder() function


// ==============================
// LESSON 9: FILTER ORDERS
// ==============================



// ==============================
// 5. REACT UI
// ==============================




  // ==============================
  // 5. REACT UI
  // ==============================

  return (
    <div className="app">

      {/* HEADER */}
      <header className="header">
        <h1>Order Processing System</h1>
        <p>Manage products and customer orders</p>
      </header>

      <main className="container">

<section className="order-search">
  <h2>Search Order</h2>

  <div className="search-controls">
    <input
      type="number"
      min="1"
      placeholder="Enter Order ID"
      value={searchOrderId}
      onChange={(e) => setSearchOrderId(e.target.value)}
    />

    <button
      type="button"
      onClick={searchOrder}
      disabled={searchLoading}
    >
      {searchLoading ? "Searching..." : "Search Order"}
    </button>
  </div>

  {paymentError && !currentOrder && (
    <p className="error">{paymentError}</p>
  )}
</section>

        {/* PRODUCT SECTION */}
        <div className="section-heading">
          <h2>Available Products</h2>
          <span>{products.length} Products</span>
        </div>

        {loading && <p>Loading products...</p>}

        {error && (
          <p className="error">{error}</p>
        )}

        {/* PRODUCT GRID */}
        <div className="product-grid">

          {products.map((product) => (

            <div
              className="product-card"
              key={product.id}
            >

              <div className="product-icon">📦</div>

              <h3>{product.name}</h3>

              <p className="description">
                {product.description || "Quality product"}
              </p>

              <p className="price">
                ₹{Number(product.price).toLocaleString("en-IN")}
              </p>

              <div className="stock">
                Stock Available: {product.stock}
              </div>

              <button
                className="order-btn"
                disabled={
                  product.stock === 0 || orderLoading
                }
                onClick={() => createOrder(product)}
              >
                {product.stock === 0
                  ? "Out of Stock"
                  : orderLoading
                    ? "Processing..."
                    : "Order Now"}
              </button>

            </div>

          ))}

        </div>

        {/* ORDER DETAILS - OUTSIDE PRODUCT GRID */}
        {currentOrder && (

          <div className="order-details">

            <h2>Order Details</h2>

            <p>
              <strong>Order ID:</strong>{" "}
              {currentOrder.orderId}
            </p>

            <p>
              <strong>Total Amount:</strong>{" "}
              ₹{Number(
                currentOrder.totalAmount
              ).toLocaleString("en-IN")}
            </p>

            <p>
              <strong>Status:</strong>{" "}
              {currentOrder.status}
            </p>

{/* CANCEL ORDER BUTTON */}
{currentOrder.status === "PENDING_PAYMENT" && (
  <div style={{ marginTop: "15px" }}>
    <button
      type="button"
      onClick={cancelOrder}
      style={{
        backgroundColor: "#ea580c",
        color: "white",
        padding: "12px 20px",
        border: "none",
        borderRadius: "8px",
        cursor: "pointer"
      }}
    >
      Cancel Order
    </button>
  </div>
)}

            {/* PAYMENT BUTTONS */}


{currentOrder.status === "PENDING_PAYMENT" && (
  <div className="payment-actions">

    <button
      type="button"
      onClick={() => processPayment(true)}
      disabled={paymentLoading}
      style={{
        backgroundColor: "green",
        color: "white",
        padding: "12px 20px",
        border: "none",
        borderRadius: "8px",
        cursor: "pointer"
      }}
    >
      Pay Successfully
    </button>

    <button
      type="button"
      onClick={() => processPayment(false)}
      disabled={paymentLoading}
      style={{
        backgroundColor: "red",
        color: "white",
        padding: "12px 20px",
        border: "none",
        borderRadius: "8px",
        cursor: "pointer"
      }}
    >
      Simulate Failed Payment
    </button>

  </div>
)}


            {paymentLoading && (
              <p>Processing payment...</p>
            )}

            {paymentError && (
              <p className="error">{paymentError}</p>
            )}

          </div>

        )}

{/* ALL ORDERS DASHBOARD */}
<section className="orders-dashboard">

{/* FILTER ORDERS BY STATUS */}
<div className="filter-container">

  <label htmlFor="statusFilter">
    Filter by Status:
  </label>

  <select
    id="statusFilter"
    value={statusFilter}
    onChange={(e) => {
      const selectedStatus = e.target.value;

      setStatusFilter(selectedStatus);
      fetchOrders(0, sortOrder, selectedStatus);
    }}
  >
    <option value="ALL">All Orders</option>
    <option value="PAID">Paid</option>
    <option value="PENDING_PAYMENT">
      Pending Payment
    </option>
    <option value="CANCELLED">Cancelled</option>
    <option value="PAYMENT_FAILED">
      Payment Failed
    </option>
  </select>

</div>

{/* SORT ORDERS */}
<div className="filter-container">

  <label htmlFor="sortOrder">
    Sort Orders:
  </label>

  <select
    id="sortOrder"
    value={sortOrder}
    onChange={(e) => {
      const selectedSort = e.target.value;

      setSortOrder(selectedSort);
      fetchOrders(0, selectedSort, statusFilter);
    }}
  >
    <option value="desc">Newest First</option>
    <option value="asc">Oldest First</option>
  </select>

</div>


  <div className="section-heading">
    <h2>All Orders</h2>
    <span>{totalOrders} Total Orders</span>
  </div>

  {ordersLoading && <p>Loading orders...</p>}

  {ordersError && (
    <p className="error">{ordersError}</p>
  )}

  {!ordersLoading && !ordersError && (
    <>
      <div className="orders-table-wrapper">
        <table className="orders-table">
          <thead>
            <tr>
              <th>Order ID</th>
              <th>Total Amount</th>
              <th>Status</th>
              <th>Created At</th>
              <th>Action</th>
            </tr>
          </thead>


<tbody>
  {orders.map((order) => (
    <tr key={order.orderId}>

      <td>#{order.orderId}</td>

      <td>
        ₹{Number(order.totalAmount).toLocaleString("en-IN")}
      </td>

      <td>
        <span className={`status-badge ${order.status}`}>
          {order.status}
        </span>
      </td>

      <td>
        {new Date(order.createdAt).toLocaleString("en-IN")}
      </td>

      <td>
        <button
          className="view-order-btn"
          onClick={() => setCurrentOrder(order)}
        >
          View
        </button>
      </td>

    </tr>
  ))}
</tbody>

        </table>

        {orders.length === 0 && (
          <p>No orders found.</p>
        )}
      </div>

      {/* PAGINATION */}
      <div className="pagination">

        <button
          disabled={ordersPage === 0}
          onClick={() => fetchOrders(ordersPage - 1)}
        >
          Previous
        </button>

        <span>
          Page {ordersPage + 1} of {Math.max(totalPages, 1)}
        </span>

        <button
          disabled={ordersPage >= totalPages - 1}
          onClick={() => fetchOrders(ordersPage + 1)}
        >
          Next
        </button>

      </div>
    </>
  )}

</section>


      </main>

    </div>
  );
}

export default App;
