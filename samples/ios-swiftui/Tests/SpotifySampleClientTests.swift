import Foundation
import SpotifySample
import XCTest

final class SpotifySampleClientTests: XCTestCase {
    private let client = SpotifySampleClient(clientId: "fixture-client")
    private let redirect = "spotify-api-kotlin-sample://callback"

    func testAuthorizationURLUsesSDKChallengeAndCallback() throws {
        let url = try client.authorizationUrl(
            verifier: "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk", state: "fixture-state"
        )
        let items = try XCTUnwrap(URLComponents(string: url)?.queryItems)
        func value(_ name: String) -> String? { items.first { $0.name == name }?.value }
        XCTAssertEqual(value("redirect_uri"), redirect)
        XCTAssertEqual(value("code_challenge"), "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")
        XCTAssertEqual(value("code_challenge_method"), "S256")
        XCTAssertEqual(value("scope"), "user-library-read")
        XCTAssertEqual(value("state"), "fixture-state")
    }

    func testCallbackFixtureDecodesCodeOnlyForMatchingState() throws {
        let callback = "\(redirect)?code=fixture%2Bcode%3D&state=fixture-state"
        XCTAssertEqual(
            try client.authorizationCode(callbackUrl: callback, expectedState: "fixture-state"), "fixture+code="
        )
        for invalidCallback in [
            "\(redirect)?code=fixture&state=other",
            "\(redirect)?code=fixture&state=fixture-state&state=fixture-state",
            "\(redirect)?code=one&code=two&state=fixture-state",
            "\(redirect)?error=access_denied&state=fixture-state",
            "\(redirect)/other?code=fixture&state=fixture-state",
            "other-scheme://callback?code=fixture&state=fixture-state"
        ] {
            XCTAssertThrowsError(
                try client.authorizationCode(callbackUrl: invalidCallback, expectedState: "fixture-state"),
                invalidCallback
            )
        }
    }
}
