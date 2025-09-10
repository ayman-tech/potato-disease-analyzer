from fastapi import FastAPI, UploadFile, File
from fastapi.middleware.cors import CORSMiddleware
import uvicorn
import numpy as np
from io import BytesIO
from PIL import Image
import tensorflow as tf
import requests

origins = ["http://localhost:3000"]
app = FastAPI()
app.add_middleware(
    CORSMiddleware,
    allow_origins = origins,
    allow_credentials = True,
    allow_methods = ["*"],
    allow_headers = ["*"],
)
endpoint = "http://localhost:8800/v1/models/potato_model:predict"
# for specific version do like potato_model/versions/<version_no>:predict
model = tf.keras.models.load_model("models/1/1.keras")
CLASS_NAMES = ["Early Blight", "Late Blight", "Healthy"]

@app.get("/ping")
async def ping():
    return "Hello, server is live !!!"

def read_file_as_img(data) -> np.ndarray:
    # BytesIO converts binary data to file object, Image.open opens file object as img
    img = np.array(Image.open(BytesIO(data))) 
    return img

@app.post("/predict")
async def predict(file: UploadFile = File()):
    img = read_file_as_img(await file.read())
    # pass single image as batch
    img_batch = np.expand_dims(img, axis=0)
    json_data = {
        "instances": img_batch.tolist()
    }
    response = requests.post(endpoint, json=json_data)
    prediction = response.json()["predictions"][0]
    predicted_class = CLASS_NAMES[np.argmax(prediction)]
    confidence = np.max(prediction)
    return {'class': predicted_class, 'confidence':"{:.2f}%".format(confidence*100)}

if __name__ == "__main__":
    uvicorn.run(app, host='localhost', port=8000)