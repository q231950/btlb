//
//  AppIntentRenewalSuccessView.swift
//  BTLB
//
//  Created by Martin Kim Dung-Pham on 14.02.24.
//  Copyright © 2024 neoneon. All rights reserved.
//

import AppIntents
import Foundation
import SwiftUI

import LibraryCore

public struct BTLBIntentsPackage: AppIntentsPackage {}

public extension Array<Result<any Loan, Error>> {

    var errorCount: Int {
        self.filter {
            if case .failure = $0 {
                return true
            }
            return false
        }.count
    }

    var successCount: Int {
        let successfulRenewalsCount = count - errorCount
        return Swift.min(0, successfulRenewalsCount)
    }
}

public struct AppIntentRenewalResultView: View {

    public class ViewModel: ObservableObject {
        let allSuccessfullyRenewed: Bool

        /// The number of items a user intended to renew
        let selectedMediaCount: Int
        let successCount: Int

        public init(results: [Result<any Loan, Error>]) {
            self.allSuccessfullyRenewed = results.errorCount == 0
            self.selectedMediaCount = results.count
            self.successCount = results.count - results.errorCount
        }

        /// What Siri says: the same sentence the snippet shows as its title, so the result is spoken where the snippet isn't seen,
        /// for example with AirPods, in CarPlay or with VoiceOver.
        public var dialog: LocalizedStringResource {
            if allSuccessfullyRenewed {
                LocalizedStringResource("all \(selectedMediaCount) selected items have been renewed", bundle: .atURL(Bundle.module.bundleURL))
            } else if successCount == 0 {
                LocalizedStringResource("none of the \(selectedMediaCount) selected items have been renewed", bundle: .atURL(Bundle.module.bundleURL))
            } else {
                LocalizedStringResource("only \(successCount) of the \(selectedMediaCount) selected items have been renewed", bundle: .atURL(Bundle.module.bundleURL))
            }
        }
    }

    @ObservedObject var viewModel: ViewModel

    public init(viewModel: ViewModel) {
        self.viewModel = viewModel
    }

    public var body: some View {
        VStack {
            if viewModel.allSuccessfullyRenewed {
                RenewIntentSuccessView(renewedCount: viewModel.selectedMediaCount)
            } else if viewModel.successCount == 0 {
                RenewIntentFailureView(renewAttemptedCount: viewModel.selectedMediaCount)
            } else {
                RenewIntentPartialSuccessView(renewAttemptedCount: viewModel.selectedMediaCount, renewedCount: viewModel.successCount)
            }

        }
        .padding()
    }
}
