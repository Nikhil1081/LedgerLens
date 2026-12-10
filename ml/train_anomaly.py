"""Train an Isolation Forest on PaySim transactions for anomaly scoring.

Dataset: PaySim (synthetic mobile-money transactions), available on Kaggle.

TODO:
- Load PaySim CSV, engineer features (amount, balance deltas, transaction type one-hot).
- Fit IsolationForest; save model artifact to S3 as model.tar.gz.
- Deploy to a SageMaker real-time endpoint named by ANOMALY_ENDPOINT.
- Delete the endpoint after demos to avoid hourly charges.
"""


def main():
    raise NotImplementedError("Implement training and SageMaker deployment.")


if __name__ == "__main__":
    main()
