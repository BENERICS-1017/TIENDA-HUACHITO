import { Component } from "@angular/core";
import { CommonModule } from "@angular/common";
import { FormsModule } from "@angular/forms";
import { injectPageState } from "./page-state";

@Component({
  selector: "app-seller-page",
  imports: [CommonModule, FormsModule],
  templateUrl: "./seller-page.html",
})
export class SellerPage {
  readonly state = injectPageState();
}
