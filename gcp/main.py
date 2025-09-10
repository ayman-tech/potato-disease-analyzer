# gcloud functions deploy predict --runtime python312 --trigger-http --memory 1024 --project molten-reserve-464817-n0

from google.cloud import storage
import tensorflow as tf
from PIL import Image
import numpy as np

BUCKET_NAME = "aym_potato_bucket"
class_names = ["Early Blight", "Late Blight", "Healthy"]
model = None

def download_blob(bucket_name, src_blob_name, dest_file_name):
    storage_client = storage.Client()
    bucket = storage_client.get_bucket(bucket_name)
    blob = bucket.blob(src_blob_name)
    blob.download_to_filename(dest_file_name)

def predict(request):
    global model
    if model is None:
        download_blob(
            bucket_name=BUCKET_NAME,
            src_blob_name="models/potatoes.keras",
            dest_file_name="/tmp/potatoes.keras"
        )
        model = tf.keras.models.load_model("/tmp/potatoes.keras")

    img = request.files["file"]
    img_data = np.array( Image.open(img).convert("RGB").resize((256,256)) )
    img_data = img_data/255
    # convert to batch of image i.e. into img array
    img_arr = tf.expand_dims(img_data,0)

    prediction = model.predict(np.array(img_arr))
    print(prediction)
    predicted_class = class_names[np.argmax(prediction[0])] # 0 added because only one img in batch
    confidence = str(round(np.max(prediction[0])*100, 2))
    return {"className": predicted_class, "confidence": confidence}