import { Component } from "@angular/core";
import { CommonModule } from "@angular/common";
import { FormsModule } from "@angular/forms";
import { LimaDatePipe, SolesPipe, PaymentLabelPipe } from "../shared/store-format.pipe";
import { injectPageState } from "./page-state";

@Component({
  selector: "app-credit-page",
  imports: [CommonModule, FormsModule, LimaDatePipe, SolesPipe, PaymentLabelPipe],
  templateUrl: "./credit-page.html",
})
export class CreditPage {
  readonly state = injectPageState();
}
