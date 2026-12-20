import Foundation
import StonksShared

@MainActor
final class AuthenticationDeploymentService {
    static let officialAddress = "https://stoat.chat"
    static let clientName = "Stonks iOS"

    private let discoverDeployment: DiscoverDeploymentUseCase
    private let loadSavedDeployment: LoadSavedDeploymentUseCase
    private let saveDeployment: SaveDeploymentUseCase

    init() {
        let repository = DeploymentRepositoryFactory.shared.create(
            store: DeploymentDefaultsStore(),
            clientName: Self.clientName,
            clientVersion: Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "1.0"
        )
        discoverDeployment = DiscoverDeploymentUseCase(repository: repository)
        loadSavedDeployment = LoadSavedDeploymentUseCase(repository: repository)
        saveDeployment = SaveDeploymentUseCase(repository: repository)
    }

    func loadSaved() async -> AuthenticationServiceResult<Deployment?> {
        await withCheckedContinuation { continuation in
            loadSavedDeployment.invoke { result, error in
                continuation.resume(returning: mapSharedAuthenticationResult(result, bridgeError: error) { value in
                    guard let value else { return nil }
                    guard let deployment = value as? Deployment else { throw AuthenticationPresentationError.unexpected }
                    return try Self.secureDeployment(deployment)
                })
            }
        }
    }

    func discover(address: String) async -> AuthenticationServiceResult<Deployment> {
        let address = address.trimmingCharacters(in: .whitespacesAndNewlines)
        guard Self.isSecureServerURL(address) else { return .failure(Self.invalidAddress) }
        return await withCheckedContinuation { continuation in
            discoverDeployment.invoke(address: address) { result, error in
                continuation.resume(returning: mapSharedAuthenticationResult(result, bridgeError: error) { value in
                    guard let deployment = value as? Deployment else { throw AuthenticationPresentationError.unexpected }
                    return try Self.secureDeployment(deployment)
                })
            }
        }
    }

    func save(_ deployment: Deployment) async -> AuthenticationServiceResult<Void> {
        await withCheckedContinuation { continuation in
            saveDeployment.invoke(deployment: deployment) { result, error in
                continuation.resume(returning: mapSharedAuthenticationResult(result, bridgeError: error) { _ in () })
            }
        }
    }

    private static func secureDeployment(_ deployment: Deployment) throws -> Deployment {
        guard isSecureServerURL(deployment.url), isSecureServerURL(deployment.endpoints.api) else {
            throw AuthenticationPresentationError(message: "This server does not offer a secure HTTPS connection.", retryable: false)
        }
        return deployment
    }

    private static func isSecureServerURL(_ address: String) -> Bool {
        guard let components = URLComponents(string: address) else { return false }
        return components.scheme?.lowercased() == "https" && components.host?.isEmpty == false
            && components.user == nil && components.password == nil && components.query == nil && components.fragment == nil
    }

    private static let invalidAddress = AuthenticationPresentationError(
        message: "Enter a complete HTTPS server address without credentials, a query, or a fragment.",
        retryable: false
    )
}

// This store is passed only to the deployment repository. Sessions use the shared Keychain store.
private final class DeploymentDefaultsStore: NSObject, KeyValueStore {
    private let defaults = UserDefaults.standard
    private let prefix = "stonks.ios."

    func read(key: String, completionHandler: @escaping (String?, Error?) -> Void) {
        completionHandler(defaults.string(forKey: prefix + key), nil)
    }

    func write(key: String, value: String, completionHandler: @escaping (Error?) -> Void) {
        defaults.set(value, forKey: prefix + key)
        completionHandler(nil)
    }

    func remove(key: String, completionHandler: @escaping (Error?) -> Void) {
        defaults.removeObject(forKey: prefix + key)
        completionHandler(nil)
    }
}
