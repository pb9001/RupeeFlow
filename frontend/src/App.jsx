import { useEffect, useState } from "react";

function App() {
  const [message, setMessage] = useState("Connecting...");

  useEffect(() => {
    fetch("http://localhost:8080/api/health")
      .then((response) => {
        if (!response.ok) throw new Error();
        return response.text();
      })
      .then((data) => setMessage(data))
      .catch(() => setMessage("Backend connection failed"));
  }, []);

  return (
    <div>
      <h1>RupeeFlow</h1>
      <p>Every rupee matters.</p>
      <h3>{message}</h3>
    </div>
  );
}

export default App;